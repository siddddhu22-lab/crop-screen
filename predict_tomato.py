"""Minimal offline CPU inference CLI for tomato-leaf symptom screening."""

from __future__ import annotations

import argparse
import os
import time
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent
DEFAULT_MODEL = Path("models/tomato10_best.pt")

# Keep Ultralytics config inside the local ignored .venv when available so
# offline runs do not depend on external or read-only user config paths.
_local_yolo_cfg = PROJECT_ROOT / ".venv" / ".yolo_config"
if (PROJECT_ROOT / ".venv").is_dir():
    _local_yolo_cfg.mkdir(parents=True, exist_ok=True)
    os.environ.setdefault("YOLO_CONFIG_DIR", str(_local_yolo_cfg))
os.environ.setdefault("YOLO_OFFLINE", "true")
os.environ.setdefault("YOLO_AUTOINSTALL", "false")
os.environ.setdefault("YOLO_VERBOSE", "False")


def resolve_project_path(raw_path: str | Path) -> Path:
    """Resolve a relative path against the project root."""
    path = Path(raw_path)
    return path if path.is_absolute() else PROJECT_ROOT / path


def load_model(model_path: Path):
    """Load and return a YOLO detection model from a local checkpoint."""
    from ultralytics import YOLO

    if not model_path.is_file():
        raise FileNotFoundError(f"Model weights not found: {model_path}")
    return YOLO(str(model_path))


def inspect_checkpoint(model_path: Path) -> tuple[str, dict[int, str]]:
    """Load the YOLO checkpoint on CPU and return its task and class-index map."""
    model = load_model(model_path)
    task = getattr(model, "task", "unknown")
    names = {int(k): str(v) for k, v in model.names.items()}
    return task, names


def run_prediction(
    model_path: Path,
    image_path: Path,
    imgsz: int = 640,
    conf: float = 0.25,
    model=None,
) -> dict:
    """Run single-image CPU detection; zero detections always yields inconclusive."""
    if not model_path.is_file():
        raise FileNotFoundError(f"Model weights not found: {model_path}")
    if not image_path.is_file():
        raise FileNotFoundError(f"Input image not found: {image_path}")

    active_model = model if model is not None else load_model(model_path)
    task = getattr(active_model, "task", "unknown")
    names = {int(k): str(v) for k, v in active_model.names.items()}

    t0 = time.perf_counter()
    results = active_model.predict(
        source=str(image_path),
        imgsz=imgsz,
        conf=conf,
        device="cpu",
        verbose=False,
    )
    elapsed_s = time.perf_counter() - t0

    detections = []
    if results and results[0].boxes is not None:
        for box in results[0].boxes:
            cls_idx = int(box.cls.item())
            detections.append(
                {
                    "class_index": cls_idx,
                    "class_name": names.get(cls_idx, str(cls_idx)),
                    "confidence": round(float(box.conf.item()), 4),
                    "bbox_xyxy": [round(float(v), 2) for v in box.xyxy[0].tolist()],
                }
            )

    detections.sort(key=lambda d: d["confidence"], reverse=True)
    status = "detected" if detections else "inconclusive"
    return {
        "task": task,
        "names": names,
        "image": str(image_path),
        "imgsz": imgsz,
        "conf_threshold": conf,
        "elapsed_seconds": round(elapsed_s, 4),
        "status": status,
        "detections": detections,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Offline CPU tomato-leaf YOLO screening")
    parser.add_argument(
        "--model",
        default=str(DEFAULT_MODEL),
        help="Path to YOLO .pt weights (relative to project root or absolute)",
    )
    parser.add_argument(
        "--image",
        required=True,
        help="Path to local tomato-leaf photo (relative to project root or absolute)",
    )
    parser.add_argument("--imgsz", type=int, default=640, help="Inference image size")
    parser.add_argument("--conf", type=float, default=0.25, help="Confidence threshold")
    args = parser.parse_args()

    model_path = resolve_project_path(args.model)
    image_path = resolve_project_path(args.image)
    out = run_prediction(model_path, image_path, imgsz=args.imgsz, conf=args.conf)

    print(f"Task: {out['task']}")
    print(f"Class map ({len(out['names'])}): {out['names']}")
    print(f"Image: {out['image']}")
    print(f"Image size: {out['imgsz']} | Conf threshold: {out['conf_threshold']}")
    print(f"Elapsed time: {out['elapsed_seconds']:.4f} s")

    if not out["detections"]:
        print("Result: inconclusive (0 detections; zero detections never implies healthy)")
        return 0

    print(f"Result: {len(out['detections'])} detection(s)")
    for i, det in enumerate(out["detections"], start=1):
        print(
            f"  [{i}] class={det['class_name']} (id={det['class_index']}) "
            f"conf={det['confidence']:.4f} bbox_xyxy={det['bbox_xyxy']}"
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
