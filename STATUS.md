# CropScreen Status

- **Project Root**: `.`
- **Last Updated**: 2026-12-06

## Current Milestone: Offline CPU Tomato-Leaf Prediction

- **Changed Files**:
  - Added `predict_tomato.py` (minimal CPU inference CLI with project-relative paths, `YOLO_OFFLINE=true`, `YOLO_AUTOINSTALL=false`, and `inconclusive` on 0 detections)
  - Updated `STATUS.md`
  - Local-only gitignored artifacts: `.venv/`, `models/tomato10_best.pt`, `samples/tomato_early_blight_wikimedia.jpg`
- **Model Provenance & Verification**:
  - Upstream repo: `https://github.com/Clzncy/cxy-tomato-yolo`
  - Resolved commit: `8d233ff529cf59dbcb50854cda691b55f84ae7db`
  - Checkpoint path: `weights/tomato10_best.pt` -> local `models/tomato10_best.pt`
  - Byte size: `40531244` bytes (verified Zip/PyTorch archive, not HTML or Git LFS pointer)
  - SHA-256: `9fc5c9f231f6368a9923675805b6f6fd088474f240b49dbe2c86b09e5f0a9961`
  - Checkpoint inspection: `task='detect'`, 10-class map `{0: 'healthy', 1: 'early_blight', 2: 'late_blight', 3: 'leaf_mold', 4: 'bacterial_spot', 5: 'septoria_leaf_spot', 6: 'target_spot', 7: 'tomato_mosaic_virus', 8: 'yellow_leaf_curl_virus', 9: 'spider_mites'}` (matches README 1:1)
- **Runtime Versions (`.venv/`)**:
  - Python `3.10.12`
  - `torch` `2.14.1+cpu`, `torchvision` `0.29.2+cpu`
  - `ultralytics` `8.4.228`, `opencv-python` `5.1.0.95`, `numpy` `2.2.6`, `pillow` `12.3.0`
- **Commands Run**:
  - `.venv/bin/python -m py_compile predict_tomato.py`
  - `.venv/bin/python predict_tomato.py --image samples/tomato_early_blight_wikimedia.jpg`
  - `.venv/bin/python predict_tomato.py --image samples/tomato_early_blight_wikimedia.jpg --conf 0.99`
  - Disconnected developer run with Ethernet and Wi-Fi unavailable: `cd ~/Projects/crop-screen && .venv/bin/python predict_tomato.py --image samples/tomato_early_blight_wikimedia.jpg`
- **Observed Result**:
  - `py_compile` exited with code `0`.
  - CPU inference at `imgsz=640`, `conf=0.25` on `samples/tomato_early_blight_wikimedia.jpg` (3072x3072 Wikimedia Commons *Alternaria solani* leaf lesions photo) completed in `1.2146 s` with 1 detection: `class=late_blight (id=2) conf=0.9680 bbox_xyxy=[0.53, 0.0, 3071.95, 3071.91]`.
  - Zero-detection check (`conf=0.99`) completed in `1.1298 s` and returned `Result: inconclusive (0 detections; zero detections never implies healthy)`.
  - **Offline CLI Execution**: **PASSED**; with Ethernet and Wi-Fi unavailable, inference completed in `1.0866 s` and returned one detection: `late_blight` (ID `2`) with score `0.9680`.
  - **Sample Prediction**: **INCORRECT**; this sample is expected to be `early_blight`, but the CLI predicted `late_blight` (ID `2`, score `0.9680`).
- **Blocker**: None for the offline CLI milestone.
- **Next Task**:
  - Continue UI integration as a separate milestone, keeping concurrent UI changes out of this CLI commit.

## Previous Milestone: Project Setup & Starter Verification

- **Observed Result**: Created project root `.` and initial `STATUS.md`; `CropScreen_Starter.zip` was not present in `Downloads/`.
