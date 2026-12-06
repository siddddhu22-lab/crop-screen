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

## Android On-Device Feasibility Check

- **Branch / Baseline**: `mobile-feasibility`, branched from published Stitch checkpoint `0e3e70764ade077f3c3281f3b465e05b82ad93a`; the worktree was clean before branching. The browser demo files were not changed and remain the fallback.
- **Time Box**: Initial feasibility pass completed within the requested 30-minute limit.
- **Local Environment**: Python `3.10.12`, PyTorch `2.14.1+cpu`, Ultralytics `8.4.228`, ONNX `1.23.2`, ONNX Runtime `1.23.2`; 21 GB free at inspection. ONNX dependencies were installed only in the ignored `.venv`.
- **Exported Model (local only)**: `models/tomato10_best.onnx` (80,405,203 bytes; SHA-256 `282ab66505cd9bf85b9985d3b3ba50bbf9d2e2deaa8ef1c21539099632fc6043`). Exported from `models/tomato10_best.pt` as fixed-shape float input `[1, 3, 640, 640]` (`images`) and raw detection output `[1, 14, 8400]` (`output0`); the 14 channels are the four box values and ten class scores, before confidence filtering/NMS. `onnx.checker` passed. `*.onnx` remains ignored; neither weights nor photos are staged.
- **Desktop ONNX Parity**: On the same `samples/tomato_early_blight_wikimedia.jpg`, both Python and ONNX Runtime CPU inference used Ultralytics preprocessing/postprocessing, `imgsz=640`, `conf=0.25`, and the same ten-class label order. Python and ONNX each returned one `late_blight` detection (class ID `2`), confidence `0.9680`, box `[0.53, 0.0, 3071.95, 3071.91]`. Automated parity assertions passed: class map and class match; confidence delta at most `0.0001`; box delta at most `0.01` pixel. This preserves the known discrepancy: the source labels this image early blight, but the model predicts late blight. ONNX Runtime provider: `CPUExecutionProvider`.
- **Android Toolchain / APK**: First concrete blocker: no Android SDK, `adb`, `sdkmanager`, `avdmanager`, or Gradle is installed; `adb devices -l` could not run (`adb: command not found`), and no SDK location was present. No phone was connected. APK build and on-device inference were not attempted; no APK path or install command is available. Desktop ONNX parity passing does not establish APK build success or device inference.
- **Physical Acceptance Test (Pending)**: After an APK is built, install it on Android, launch it fresh in airplane mode with the laptop switched off, select a photo stored on the phone, and confirm the local ONNX model displays the possible finding in Marathi (or an inconclusive state for zero detections). This test has not been run.
- **Next Single Action**: Siddhu: provide/install an Android SDK + platform tools and connect an Android phone so the minimal APK can be built and physically tested.
