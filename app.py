"""Local offline HTTP server for Marathi/English tomato-leaf symptom screening."""

from __future__ import annotations

import argparse
import io
import json
import socket
import tempfile
import threading
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

import cv2
import numpy as np
from PIL import Image, UnidentifiedImageError

from predict_tomato import (
    DEFAULT_MODEL,
    PROJECT_ROOT,
    load_model,
    resolve_project_path,
    run_prediction,
)

DEFAULT_INDEX = Path("index.html")
DEFAULT_LABELS = Path("labels_mr.json")
LOCAL_DATA_FILES = {
    "/management_cards.json": PROJECT_ROOT / "management_cards.json",
    "/maharashtra_schemes.json": PROJECT_ROOT / "maharashtra_schemes.json",
}
MAX_UPLOAD_BYTES = 25 * 1024 * 1024
SUPPORTED_CROP = "tomato"
PHOTO_QUALITY_MAX_EDGE = 640
BLUR_SCORE_THRESHOLD = 0.03
EXPOSURE_FRACTION_THRESHOLD = 0.25


def load_label_map(labels_path: Path) -> dict[str, dict[str, str]]:
    """Load the local English/Marathi structured class metadata map."""
    with labels_path.open("r", encoding="utf-8") as fh:
        raw = json.load(fh)
    normalized: dict[str, dict[str, str]] = {}
    for key, value in raw.items():
        if isinstance(value, dict):
            normalized[str(key)] = {str(k): str(v) for k, v in value.items()}
        else:
            normalized[str(key)] = {"mr_label": str(value), "en_label": str(key)}
    return normalized


def map_class_info(class_name: str, label_map: dict[str, dict[str, str]]) -> tuple[dict[str, str], bool]:
    """Return bilingual class metadata for a verified class name, or an explicit fallback."""
    if class_name in label_map:
        entry = label_map[class_name]
        return (
            {
                "marathi_label": entry.get("mr_label", class_name),
                "english_label": entry.get("en_label", class_name),
                "category_mr": entry.get("category_mr", "तपासणी वर्ग"),
                "category_en": entry.get("category_en", "Screening class"),
                "description_mr": entry.get(
                    "mr_description",
                    "या वर्गासाठी तपशीलवार माहिती तज्ज्ञ पुनरावलोकनाखाली आहे.",
                ),
                "description_en": entry.get(
                    "en_description",
                    "Detailed guidance for this class is pending expert review.",
                ),
                "next_step_mr": entry.get(
                    "mr_next_step",
                    "प्रत्यक्ष निदानासाठी कृषी तज्ज्ञांचा सल्ला घ्या.",
                ),
                "next_step_en": entry.get(
                    "en_next_step",
                    "Consult an agricultural specialist for confirmation.",
                ),
                "review_status": entry.get("review_status", "expert_review_fallback"),
            },
            False,
        )

    return (
        {
            "marathi_label": f"अनोळखी लक्षण (मॅप न केलेले लेबल: {class_name})",
            "english_label": f"Unmapped class ({class_name})",
            "category_mr": "मॅप न केलेले लेबल",
            "category_en": "Unmapped label",
            "description_mr": "मॉडेलने दिलेले हे लेबल स्थानिक मराठी सूचीमध्ये मॅप केलेले नाही.",
            "description_en": "This checkpoint label is not mapped in the local guidance file.",
            "next_step_mr": "कृपया स्पष्ट फोटोसह कृषी तज्ज्ञांचा सल्ला घ्या.",
            "next_step_en": "Consult an agricultural specialist with clear field photos.",
            "review_status": "unmapped_fallback",
        },
        True,
    )


def validate_image_bytes(raw_bytes: bytes) -> str:
    """Validate uploaded bytes as a readable image and return normalized extension."""
    if not raw_bytes:
        raise ValueError("Empty file uploaded.")
    try:
        with Image.open(io.BytesIO(raw_bytes)) as img:
            fmt = (img.format or "jpg").lower()
            img.verify()
        with Image.open(io.BytesIO(raw_bytes)) as img:
            img.load()
    except (UnidentifiedImageError, ModuleNotFoundError, OSError, SyntaxError, ValueError) as exc:
        raise ValueError(f"Unreadable or unsupported image file: {exc}") from exc
    return "jpg" if fmt == "jpeg" else fmt


def assess_photo_quality(raw_bytes: bytes) -> dict[str, float | bool]:
    """Assess a resized copy for capture-quality hints; never alter inference input."""
    image = cv2.imdecode(np.frombuffer(raw_bytes, dtype=np.uint8), cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError("Unreadable image data.")

    height, width = image.shape[:2]
    scale = min(1.0, PHOTO_QUALITY_MAX_EDGE / max(height, width))
    resized = cv2.resize(
        image,
        (max(1, round(width * scale)), max(1, round(height * scale))),
        interpolation=cv2.INTER_AREA if scale < 1 else cv2.INTER_LINEAR,
    )
    gray = cv2.cvtColor(resized, cv2.COLOR_BGR2GRAY)
    blur_variance = float(cv2.Laplacian(gray, cv2.CV_64F).var())
    blur_score = blur_variance / max(float(gray.var()), 1.0)
    dark_fraction = float(np.count_nonzero(gray <= 40) / gray.size)
    bright_fraction = float(np.count_nonzero(gray >= 220) / gray.size)

    return {
        "blur_variance": round(blur_variance, 2),
        "blur_score": round(blur_score, 4),
        "dark_fraction": round(dark_fraction, 4),
        "bright_fraction": round(bright_fraction, 4),
        "blur_warning": blur_score < BLUR_SCORE_THRESHOLD,
        "dark_warning": dark_fraction >= EXPOSURE_FRACTION_THRESHOLD,
        "bright_warning": bright_fraction >= EXPOSURE_FRACTION_THRESHOLD,
    }


class ScreeningAppState:
    """Shared local model, label map, and lock for the HTTP server."""

    def __init__(
        self,
        model_path: Path,
        labels_path: Path,
        index_path: Path,
        imgsz: int = 640,
        conf: float = 0.25,
    ) -> None:
        self.model_path = model_path
        self.labels_path = labels_path
        self.index_path = index_path
        self.imgsz = imgsz
        self.conf = conf
        self.label_map = load_label_map(labels_path)
        self._lock = threading.Lock()
        self._model = load_model(model_path) if model_path.is_file() else None

    def predict_bytes(self, raw_bytes: bytes, crop: str = SUPPORTED_CROP) -> tuple[HTTPStatus, dict]:
        """Validate crop and image bytes, then run local CPU inference."""
        if crop != SUPPORTED_CROP:
            return (
                HTTPStatus.BAD_REQUEST,
                {
                    "ok": False,
                    "error_type": "unsupported_crop",
                    "message": "सध्या फक्त टोमॅटो (Tomato) पिकाची तपासणी उपलब्ध आहे.",
                    "message_mr": "सध्या फक्त टोमॅटो (Tomato) पिकाची तपासणी उपलब्ध आहे.",
                    "message_en": f"Only '{SUPPORTED_CROP}' leaf screening is supported in this pass.",
                    "detail": f"Unsupported crop: {crop}",
                },
            )

        try:
            ext = validate_image_bytes(raw_bytes)
        except ValueError as exc:
            return (
                HTTPStatus.BAD_REQUEST,
                {
                    "ok": False,
                    "error_type": "unreadable_image",
                    "message": "तांत्रिक त्रुटी (अवाचनीय फाइल): हा फोटो वाचता आला नाही. कृपया वैध इमेज फाइल निवडा.",
                    "message_mr": "तांत्रिक त्रुटी (अवाचनीय फाइल): हा फोटो वाचता आला नाही. कृपया वैध इमेज फाइल निवडा.",
                    "message_en": "Technical error (unreadable file): This image could not be decoded. Please choose a valid image file.",
                    "detail": str(exc),
                },
            )

        if not self.model_path.is_file():
            return (
                HTTPStatus.SERVICE_UNAVAILABLE,
                {
                    "ok": False,
                    "error_type": "missing_model",
                    "message": "तांत्रिक त्रुटी (मॉडेल अनुपलब्ध): स्थानिक मॉडेल फाइल उपलब्ध नाही.",
                    "message_mr": "तांत्रिक त्रुटी (मॉडेल अनुपलब्ध): स्थानिक मॉडेल फाइल उपलब्ध नाही.",
                    "message_en": "Technical error (missing model): Local checkpoint file is unavailable.",
                    "detail": f"Model weights not found: {self.model_path.name}",
                },
            )

        with self._lock:
            try:
                if self._model is None:
                    self._model = load_model(self.model_path)
                with tempfile.TemporaryDirectory() as tmp_dir:
                    img_path = Path(tmp_dir) / f"upload.{ext}"
                    img_path.write_bytes(raw_bytes)
                    out = run_prediction(
                        self.model_path,
                        img_path,
                        imgsz=self.imgsz,
                        conf=self.conf,
                        model=self._model,
                    )
            except FileNotFoundError as exc:
                return (
                    HTTPStatus.SERVICE_UNAVAILABLE,
                    {
                        "ok": False,
                        "error_type": "missing_model",
                        "message": "तांत्रिक त्रुटी (मॉडेल अनुपलब्ध): स्थानिक मॉडेल फाइल उपलब्ध नाही.",
                        "message_mr": "तांत्रिक त्रुटी (मॉडेल अनुपलब्ध): स्थानिक मॉडेल फाइल उपलब्ध नाही.",
                        "message_en": "Technical error (missing model): Local checkpoint file is unavailable.",
                        "detail": str(exc),
                    },
                )
            except Exception as exc:  # noqa: BLE001
                return (
                    HTTPStatus.INTERNAL_SERVER_ERROR,
                    {
                        "ok": False,
                        "error_type": "inference_error",
                        "message": "तांत्रिक त्रुटी (तपासणी अयशस्वी): प्रतिमा तपासताना तांत्रिक अडचण आली.",
                        "message_mr": "तांत्रिक त्रुटी (तपासणी अयशस्वी): प्रतिमा तपासताना तांत्रिक अडचण आली.",
                        "message_en": "Technical error (inference failed): Unable to complete screening for this photo.",
                        "detail": str(exc),
                    },
                )

        if not out["detections"]:
            return (
                HTTPStatus.OK,
                {
                    "ok": True,
                    "crop": SUPPORTED_CROP,
                    "status": "inconclusive",
                    "class_name": None,
                    "marathi_label": "निष्कर्ष अनिश्चित आहे (स्पष्ट लक्षणे आढळली नाहीत).",
                    "english_label": "Inconclusive (no clear leaf detections).",
                    "description_mr": "शून्य निदान म्हणजे पान निरोगी आहे असे नाही. फोटोतील प्रकाश, फोकस किंवा अंतर अस्पष्ट असू शकते.",
                    "description_en": "Zero detections never implies the leaf is healthy. Lighting, focus, or framing may be unclear.",
                    "next_step_mr": "पानाचा उजेडात स्पष्ट व जवळचा फोटो घेऊन पुन्हा तपासा किंवा कृषी तज्ज्ञांचा सल्ला घ्या.",
                    "next_step_en": "Take a clearer close-up photo in good daylight and screen again, or consult an agricultural specialist.",
                    "review_status": "inconclusive",
                    "affected_area_measured": False,
                    "unmapped": False,
                    "elapsed_seconds": out["elapsed_seconds"],
                },
            )

        top = out["detections"][0]
        info, unmapped = map_class_info(top["class_name"], self.label_map)
        return (
            HTTPStatus.OK,
            {
                "ok": True,
                "crop": SUPPORTED_CROP,
                "status": "detected",
                "class_name": top["class_name"],
                "class_index": top["class_index"],
                **info,
                "affected_area_measured": False,
                "unmapped": unmapped,
                "elapsed_seconds": out["elapsed_seconds"],
            },
        )


def make_handler(state: ScreeningAppState):
    """Create a request handler bound to the shared screening state."""

    class ScreeningHandler(BaseHTTPRequestHandler):
        def log_message(self, format: str, *args) -> None:  # noqa: A002
            return

        def _send_json(self, status: HTTPStatus, payload: dict) -> None:
            body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self) -> None:  # noqa: N802
            parsed = urlparse(self.path)
            if parsed.path in {"/", "/index.html"}:
                if not state.index_path.is_file():
                    self._send_json(
                        HTTPStatus.NOT_FOUND,
                        {"ok": False, "error_type": "missing_ui", "detail": "index.html not found"},
                    )
                    return
                html_bytes = state.index_path.read_bytes()
                self.send_response(HTTPStatus.OK)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Cache-Control", "no-store")
                self.send_header("Content-Length", str(len(html_bytes)))
                self.end_headers()
                self.wfile.write(html_bytes)
                return

            if parsed.path in LOCAL_DATA_FILES:
                data_path = LOCAL_DATA_FILES[parsed.path]
                if not data_path.is_file():
                    self._send_json(
                        HTTPStatus.NOT_FOUND,
                        {"ok": False, "error_type": "missing_local_data"},
                    )
                    return
                data_bytes = data_path.read_bytes()
                self.send_response(HTTPStatus.OK)
                self.send_header("Content-Type", "application/json; charset=utf-8")
                self.send_header("Cache-Control", "no-store")
                self.send_header("Content-Length", str(len(data_bytes)))
                self.end_headers()
                self.wfile.write(data_bytes)
                return

            if parsed.path == "/api/health":
                self._send_json(
                    HTTPStatus.OK,
                    {
                        "ok": True,
                        "crop": SUPPORTED_CROP,
                        "model_present": state.model_path.is_file(),
                        "labels_count": len(state.label_map),
                        "imgsz": state.imgsz,
                        "conf": state.conf,
                    },
                )
                return

            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error_type": "not_found"})

        def do_POST(self) -> None:  # noqa: N802
            parsed = urlparse(self.path)
            if parsed.path not in {"/api/predict", "/api/photo-quality"}:
                self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error_type": "not_found"})
                return

            query = parse_qs(parsed.query)
            crop = (query.get("crop") or [self.headers.get("X-Crop", SUPPORTED_CROP)])[0].strip().lower()

            try:
                content_length = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                self._send_json(
                    HTTPStatus.BAD_REQUEST,
                    {
                        "ok": False,
                        "error_type": "unreadable_image",
                        "message": "तांत्रिक त्रुटी (अवाचनीय फाइल): अवैध विनंती लांबी.",
                        "message_mr": "तांत्रिक त्रुटी (अवाचनीय फाइल): अवैध विनंती लांबी.",
                        "message_en": "Technical error (unreadable file): Invalid Content-Length header.",
                        "detail": "Invalid Content-Length header",
                    },
                )
                return

            if content_length <= 0:
                self._send_json(
                    HTTPStatus.BAD_REQUEST,
                    {
                        "ok": False,
                        "error_type": "unreadable_image",
                        "message": "तांत्रिक त्रुटी (अवाचनीय फाइल): रिकामी फाइल निवडली आहे.",
                        "message_mr": "तांत्रिक त्रुटी (अवाचनीय फाइल): रिकामी फाइल निवडली आहे.",
                        "message_en": "Technical error (unreadable file): Empty file uploaded.",
                        "detail": "Empty request body",
                    },
                )
                return

            if content_length > MAX_UPLOAD_BYTES:
                self._send_json(
                    HTTPStatus.REQUEST_ENTITY_TOO_LARGE,
                    {
                        "ok": False,
                        "error_type": "file_too_large",
                        "message": "तांत्रिक त्रुटी (मोठी फाइल): कृपया २५ MB पेक्षा लहान फोटो निवडा.",
                        "message_mr": "तांत्रिक त्रुटी (मोठी फाइल): कृपया २५ MB पेक्षा लहान फोटो निवडा.",
                        "message_en": "Technical error (file too large): Please choose a photo under 25 MB.",
                        "detail": f"Payload size {content_length} exceeds limit",
                    },
                )
                return

            raw_bytes = self.rfile.read(content_length)
            if parsed.path == "/api/photo-quality":
                try:
                    quality = assess_photo_quality(raw_bytes)
                except (ValueError, cv2.error) as exc:
                    self._send_json(
                        HTTPStatus.BAD_REQUEST,
                        {"ok": False, "error_type": "unreadable_image", "detail": str(exc)},
                    )
                    return
                self._send_json(HTTPStatus.OK, {"ok": True, **quality})
                return

            status, payload = state.predict_bytes(raw_bytes, crop=crop)
            self._send_json(status, payload)

    return ScreeningHandler


def _detect_lan_ip() -> str | None:
    """Return a best-effort private LAN IP without making external network requests."""
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
            sock.connect(("10.255.255.255", 1))
            return sock.getsockname()[0]
    except OSError:
        return None


def main() -> int:
    parser = argparse.ArgumentParser(description="Run local Marathi/English CropScreen web server")
    parser.add_argument("--host", default="127.0.0.1", help="Bind address (default: 127.0.0.1)")
    parser.add_argument("--port", type=int, default=8000, help="Bind port (default: 8000)")
    parser.add_argument("--model", default=str(DEFAULT_MODEL), help="Project-relative model path")
    parser.add_argument("--labels", default=str(DEFAULT_LABELS), help="Project-relative labels JSON")
    parser.add_argument("--imgsz", type=int, default=640, help="Inference image size")
    parser.add_argument("--conf", type=float, default=0.25, help="Confidence threshold")
    args = parser.parse_args()

    state = ScreeningAppState(
        model_path=resolve_project_path(args.model),
        labels_path=resolve_project_path(args.labels),
        index_path=PROJECT_ROOT / DEFAULT_INDEX,
        imgsz=args.imgsz,
        conf=args.conf,
    )
    server = ThreadingHTTPServer((args.host, args.port), make_handler(state))
    print(f"CropScreen server listening on http://{args.host}:{args.port} (model_present={state.model_path.is_file()})")
    if args.host == "0.0.0.0":
        lan_ip = _detect_lan_ip()
        lan_hint = f"http://{lan_ip}:{args.port}/" if lan_ip else f"http://<laptop-lan-ip>:{args.port}/"
        print(f"LAN access enabled (inference runs on this laptop): open {lan_hint} from phone")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
