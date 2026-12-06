# CropScreen Status

- **Project Root**: `.`
- **Pre-checkpoint HEAD**: `3307634a3045aa86ae7c0f970c5dc30cedfa8e7a` (`main`)
- **Last Updated**: 2026-12-06

## Browser integration handoff

- **Current Owner**: Antigravity (Copilot owns Git commits/pushes)
- **Files Changed**:
  - `index.html` (responsive Marathi/English farmer flow built from `Downloads/CropScreen_Starter.zip` + design specification; `~/Downloads/cropscreen-stitch/` was absent)
  - `app.py` (local `ThreadingHTTPServer` on `127.0.0.1:8000` with opt-in `--host 0.0.0.0`, unique `TemporaryDirectory` per request, bilingual structured finding + technical errors)
  - `labels_mr.json` (10 verified checkpoint classes with Marathi/English labels, reviewed draft notes for `early_blight`/`late_blight`, photo-specific `healthy` note, expert-review fallback for remaining classes)
  - `predict_tomato.py` (added `load_model` and optional cached `model=None` to `run_prediction`; CLI and `conf=0.25` preserved)
  - `STATUS.md`
- **Checkpoints**:
  - [x] **Baseline inspection**: Verified `HEAD` (`3307634`), `git status -uall`, `run_prediction()` signature, and confirmed `~/Downloads/cropscreen-stitch/` is absent (`~/Downloads/CropScreen_Starter.zip` used for starter styling/Marathi structure).
  - [x] **Checkpoint 1 — Connect one photo to the real model**: Reused `app.py` (`ThreadingHTTPServer`, unique temp dir cleanup per request, `unreadable_image`/`missing_model` errors) + `predict_tomato.py`. Endpoint smoke test returned `late_blight` in `1.1176 s`.
  - [x] **Checkpoint 2 — Integrate design & farmer flow**: Implemented Marathi/English toggle, Tomato selector, camera (`capture="environment"`) + gallery (`#photo`) inputs, responsive side-by-side desktop (`>=720px`) / stacked phone (`<720px`) layout, `पान तपासा`, `तपासणी सुरू आहे…`, `संभाव्य निष्कर्ष`, duplicate-submit lock, `AbortController` + `requestSeq` stale-response guard, and verified 10-class mapping (zero detections = inconclusive; invalid/model error = technical error; photo-specific healthy note; zero external assets).
  - [x] **Checkpoint 3 — Content and scope**: Added reviewed preliminary draft notes for `early_blight` and `late_blight`, expert-review fallback for remaining classes, explicit unmeasured affected-area disclosure, zero invented quantities/prices/recovery/severity, and offline-safe `https://mahadbt.maharashtra.gov.in/` resource link.
  - [x] **Checkpoint 4 — Test and hand off**: Ran CLI regression and endpoint test suite; documented loopback + opt-in LAN commands below.
- **Launch Commands & Local URL**:
  - **Tested Laptop Launch Command (default loopback)**:
    `cd ~/Projects/crop-screen && .venv/bin/python app.py`
    -> Open `http://127.0.0.1:8000/`
  - **Opt-in LAN Launch Command (phone demo on same private Wi-Fi/hotspot, internet off)**:
    `cd ~/Projects/crop-screen && .venv/bin/python app.py --host 0.0.0.0 --port 8000`
    -> Open `http://<laptop-lan-ip>:8000/` from the phone browser (server prints detected LAN IP; inference runs on the laptop).
- **Tests Passed / Failed / Pending**:
  - **Passed (Syntax & CLI Regression)**:
    - `.venv/bin/python -m py_compile predict_tomato.py app.py` -> exit `0`
    - `.venv/bin/python predict_tomato.py --image samples/tomato_early_blight_wikimedia.jpg` -> `late_blight (id=2) conf=0.9680` in `1.1773 s` (preserves known domain-shift disagreement with Wikimedia *Alternaria solani* source label; earlier disconnected CLI run also passed in `1.0866 s`).
  - **Passed (HTTP Endpoint & Backend Tests — recorded strictly as endpoint tests)**:
    - `GET /` served local `index.html` with `पान तपासणी`, `पान तपासा`, `तपासणी सुरू आहे…`, `संभाव्य निष्कर्ष`, `capture="environment"`, and `https://mahadbt.maharashtra.gov.in/`.
    - `GET /api/health` on `http://127.0.0.1:8000` returned `{"ok": true, "crop": "tomato", "model_present": true, "labels_count": 10, "imgsz": 640, "conf": 0.25}`.
    - `POST /api/predict?crop=tomato` on `samples/tomato_early_blight_wikimedia.jpg` agreed with CLI: `late_blight`, `उशिरा येणारा करपा (लेट ब्लाइट — संभाव्य)`, `review_status='research_draft'`, `affected_area_measured=False` (`1.1324 s`).
    - `POST /api/predict?crop=tomato` on `b'not an image'` returned HTTP `400 unreadable_image`.
    - `POST /api/predict?crop=wheat` returned HTTP `400 unsupported_crop`.
    - `ScreeningAppState(..., conf=0.99)` returned `status='inconclusive'`; `ScreeningAppState(Path('models/missing.pt'), ...)` returned HTTP `503 missing_model`.
  - **Failed**: None in CLI or HTTP endpoint tests.
  - **Pending (Live Browser & Physical Phone Acceptance)**:
    - Interactive browser DOM test of photo preview, `पान तपासा`, replacing the photo to clear previous result, and invalid-file UI recovery on `http://127.0.0.1:8000/` (automated `browser` subagent previously failed with 503 model capacity; requires user browser check or retry approval).
    - Physical phone test over private LAN with internet off (`--host 0.0.0.0 --port 8000`).
- **Next Single Action**:
  - Begin the Stitch styling pass on top of this browser checkpoint; interactive browser and physical phone acceptance checks remain pending.

## Earlier Baseline Evidence

- **Model**: `models/tomato10_best.pt` (`40531244` bytes, SHA-256 `9fc5c9f231f6368a9923675805b6f6fd088474f240b49dbe2c86b09e5f0a9961`, `Clzncy/cxy-tomato-yolo` @ `8d233ff529cf59dbcb50854cda691b55f84ae7db`).
- **Runtime**: Python `3.10.12`, `torch 2.14.1+cpu`, `torchvision 0.29.2+cpu`, `ultralytics 8.4.228`, `opencv-python 5.1.0.95`, `numpy 2.2.6`, `pillow 12.3.0`.
- **Disconnected CLI Baseline**: With Wi-Fi and Ethernet disconnected, `samples/tomato_early_blight_wikimedia.jpg` returned `late_blight`, score `0.9680`, in `1.0866 s` (disagreed with source *Alternaria solani* label).
