# CropScreen Status

- **Project Root**: `.`
- **Stitch Styling Base**: `90772cc83c46f68e3d0032d5ec721adc2e700fa1` (`main`)
- **Last Updated**: 2026-12-06

## Stitch styling pass

- **Current Owner**: Copilot (Stitch styling pass and Git commit/push)
- **Changed Files**:
  - `index.html` (Stitch-inspired responsive layout, local inline SVGs, updated English/Marathi phone-to-laptop privacy copy, possible-finding caveat, and same-file replacement handling)
  - `STATUS.md` (separate endpoint and interactive browser test records; physical phone test remains pending)
- **Retained App Files**: `app.py`, `labels_mr.json`, and `predict_tomato.py` continue to provide the local server, bilingual findings, and real model endpoint.
- **Design Reference**: `Downloads/cropscreen-stitch/stitch_marathi_crop_leaf_inspector/` developer handoff, design system, and desktop/mobile screenshots. Uses system fonts and inline SVG; no external runtime image, font, or script assets.
- **Checkpoints**:
  - [x] **Baseline inspection**: Verified clean `main` at published `90772cc` with `origin/main` aligned; the Stitch reference directory was present.
  - [x] **Checkpoint 1 — Connect one photo to the real model**: Reused `app.py` (`ThreadingHTTPServer`, unique temp dir cleanup per request, `unreadable_image`/`missing_model` errors) + `predict_tomato.py`. Endpoint smoke test returned `late_blight` in `1.1176 s`.
  - [x] **Checkpoint 2 — Integrate design & farmer flow**: Implemented Marathi/English toggle, camera (`capture="environment"`) + gallery (`#photo`) inputs, desktop split and mobile stack at `768px`, `पान तपासा`, `तपासणी सुरू आहे…`, duplicate-submit lock, `AbortController` + `requestSeq` stale-response guard, and 10-class mapping (zero detections = inconclusive; invalid/model error = technical error; zero external assets).
  - [x] **Checkpoint 3 — Content and scope**: Added reviewed preliminary draft notes for `early_blight` and `late_blight`, expert-review fallback for remaining classes, explicit unmeasured affected-area disclosure, zero invented quantities/prices/recovery/severity, and offline-safe `https://mahadbt.maharashtra.gov.in/` resource link.
  - [x] **Checkpoint 4 — Stitch styling**: Applied warm off-white and green tokens, flat bordered cards, inline icons, accessible touch targets, responsive photo/result layout, and local-network privacy wording. Upload, prediction, language switching, stale-response protection, inconclusive, and error states retained.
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
  - **Passed (HTTP Endpoint Tests — kept separate from browser tests)**:
    - `GET /` served local `index.html` with `पान तपासणी`, `पान तपासा`, `तपासणी सुरू आहे…`, `संभाव्य निष्कर्ष`, `capture="environment"`, and `https://mahadbt.maharashtra.gov.in/`.
    - `GET /api/health` on `http://127.0.0.1:8000` returned `{"ok": true, "crop": "tomato", "model_present": true, "labels_count": 10, "imgsz": 640, "conf": 0.25}`.
    - `POST /api/predict?crop=tomato` on `samples/tomato_early_blight_wikimedia.jpg` agreed with CLI: `late_blight`, `उशिरा येणारा करपा (लेट ब्लाइट — संभाव्य)`, `review_status='research_draft'`, `affected_area_measured=False` (`1.1324 s`).
    - `POST /api/predict?crop=tomato` on `b'not an image'` returned HTTP `400 unreadable_image`.
    - `POST /api/predict?crop=wheat` returned HTTP `400 unsupported_crop`.
    - `ScreeningAppState(..., conf=0.99)` returned `status='inconclusive'`; `ScreeningAppState(Path('models/missing.pt'), ...)` returned HTTP `503 missing_model`.
    - Restyled-page recheck: health endpoint reported `model_present=true`, 10 labels; known-photo POST returned `late_blight` with HTTP `200` (the reference sample is expected to be `early_blight`); unreadable bytes returned HTTP `400 unreadable_image`.
  - **Passed (Interactive Browser Tests — integrated browser, distinct from endpoint tests)**:
    - Desktop `1280x900`: photo-left/results-right layout, no horizontal overflow.
    - Mobile `390x844`: stacked layout with no horizontal overflow; initial heading precedes photo, and after prediction the photo precedes the finding.
    - Selected the known `tomato_early_blight_wikimedia.jpg`; `पान तपासा` completed a real prediction and showed `late_blight` for an `early_blight` reference sample as a **possible finding, not a confirmed diagnosis**. This verifies the UI flow, not model accuracy.
    - Re-selected the same photo after a result: previous result cleared and preview became ready for another prediction.
    - Unreadable PNG fixture showed the browser decode error; selecting the known photo cleared the error and a new prediction completed.
    - English and Marathi toggles updated the phone-to-laptop/private-network privacy copy; both state that screening does not require internet.
  - **Failed**: None in endpoint or interactive browser checks.
  - **Pending (Physical Phone Verification)**:
    - Open the app from a phone over the laptop's private LAN with internet off. This was not run; no result from Siddhu was supplied.
- **Next Single Action**:
  - Siddhu: verify the app on a physical phone over the private local network with internet off and report the result.

## Earlier Baseline Evidence

- **Model**: `models/tomato10_best.pt` (`40531244` bytes, SHA-256 `9fc5c9f231f6368a9923675805b6f6fd088474f240b49dbe2c86b09e5f0a9961`, `Clzncy/cxy-tomato-yolo` @ `8d233ff529cf59dbcb50854cda691b55f84ae7db`).
- **Runtime**: Python `3.10.12`, `torch 2.14.1+cpu`, `torchvision 0.29.2+cpu`, `ultralytics 8.4.228`, `opencv-python 5.1.0.95`, `numpy 2.2.6`, `pillow 12.3.0`.
- **Disconnected CLI Baseline**: With Wi-Fi and Ethernet disconnected, `samples/tomato_early_blight_wikimedia.jpg` returned `late_blight`, score `0.9680`, in `1.0866 s` (disagreed with source *Alternaria solani* label).
