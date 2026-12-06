# CropScreen Status

- **Project Root**: `.`
- **Stitch Styling Base**: `90772cc83c46f68e3d0032d5ec721adc2e700fa1` (`main`)
- **Last Updated**: 2026-12-06

## Farmer guidance milestone

- **Branch / Baseline**: `feature/farmer-guidance`, created from latest fetched `origin/main` at `0e3e70764ade077f3c3281f3b465e05b82ad93a`. The existing `mobile-feasibility` branch remains at `47a2e8eff724826993eaa90bb25126f0f6607ab1`; local ignored `models/tomato10_best.onnx` remains present.
- **Checkpoint 1 — Photo-quality feedback**: Implemented `POST /api/photo-quality` with OpenCV; only a decoded copy is resized to a 640-pixel maximum long edge and assessed. The original file remains the unchanged `/api/predict` body.
- **Provisional capture hints**: Blur warning when Laplacian variance divided by grayscale variance is below `0.03`; dark warning when at least `25%` of resized grayscale pixels are `<=40`; bright warning when at least `25%` are `>=220`. These are uncalibrated capture-quality hints, not disease/model-quality claims.
- **Checkpoint 1 — Local checks**: `.venv/bin/python -m py_compile app.py predict_tomato.py` passed. On the original `tomato_early_blight_wikimedia.jpg`, quality API returned blur score `0.1109`, dark fraction `0.0168`, bright fraction `0.0815`; no warnings. Labeled generated fixtures: sigma-4 Gaussian blur fired only blur warning (score `0.0149`); factor-0.3 dark image fired only dark warning (`0.6417` dark fraction); factor-1.8 overexposed image fired only bright warning (`0.4794` bright fraction). HTTP checks: original quality POST `200`; unreadable bytes `400 unreadable_image`. The Python prediction on the untouched original remains `late_blight` ID `2`, confidence `0.9680`, same box `[0.53, 0.0, 3071.95, 3071.91]`.
- **Checkpoint 2 — Draft management cards**: Added `management_cards.json`, keyed exactly by `early_blight` and `late_blight`, using the official [NIPHM Tomato IPM Package](https://niphm.gov.in/IPMPackages/Tomato.pdf) and existing bilingual symptom clues. The 2014-era PDF is treated as draft context only; agronomist review remains pending. The UI separates cultural options, biological options, and chemical product references. No biological option or chemical product/dose is claimed where the cited source does not support one; there is no automatic prescription, cost, recovery-time, severity, or dose estimate. No separate Gemini research artifact was supplied; the cited NIPHM document and existing class labels were used as draft material.
- **Checkpoint 3 — Maharashtra scheme cards**: Added `maharashtra_schemes.json` with bilingual, locally served summaries and review date `2026-12-06`. Links are specific official MahaDBT pages for Per Drop More Crop and the portal's “Sub-mission on Farm Mechanization” page. The second card retains the requested Sub-Mission on Agricultural Mechanization title and discloses the portal's current page title. No eligibility or subsidy amount is inferred.
- **Checkpoint 2/3 — Browser checks**: On `http://127.0.0.1:8010/`, the original sample passed quality without a warning and actual `/api/predict` returned `late_blight` (matching Python CLI baseline). Labeled browser prediction fixtures showed the correct management card for `early_blight` (3 cultural options) and `late_blight` (2); `leaf_mold` retained the existing fallback with no disease management card; an inconclusive fixture retained its inconclusive state and showed no disease card. Marathi/English switching updated both result and scheme copy. With the browser context offline after local content loaded, both scheme summaries and official links remained visible, each with the review date. Scheme page URLs were fetched and verified from MahaDBT.
- **Photo-quality browser checks**: On the same browser page, original sample produced no warning; sigma-4 blur fixture showed one actionable blur message; factor-0.3 dark fixture showed the dark warning; factor-1.8 bright fixture showed the overexposure warning. Continue worked for each warning; the retake control cleared the selected blurred fixture; English warning text and acknowledged-warning dismissal across language changes were verified. Physical-phone camera behavior remains a manual check.
- **Launch**: `cd ~/Projects/crop-screen && .venv/bin/python app.py` serves `http://127.0.0.1:8000/`. The feature branch acceptance server on port `8010` returned health `model_present=true`, 10 labels, and HTTP `200` for both local data files.
- **Remaining manual check**: Siddhu: verify camera capture and local-network use on a physical phone; browser/device behavior was not verified on hardware.

## Laptop acceptance test (2026-12-06)

- **Branch / Starting Point**: Clean `feature/farmer-guidance` at `d3edbb9b967f409215dee853ffbaf9bfe40f7cd9`; `main` was not changed. The downloaded `~/Downloads/image.webp` remained outside the repository.
- **CLI — Candidate**: Ran `.venv/bin/python predict_tomato.py --image "$HOME/Downloads/image.webp"` with default confidence threshold `0.25`. Output: task `detect`; 10-class map; image was the user-provided local candidate (not tracked); image size `640`; confidence threshold `0.25`; elapsed `1.0553 s`; one detection: `late_blight` (ID `2`), confidence `0.9771`, box `[0.06, 0.0, 373.31, 280.0]`. This disagrees with the user's expected `healthy` class.
- **Laptop App / Browser**: The app was already running as `.venv/bin/python app.py` on `127.0.0.1:8000`; `/api/health` returned model present, 10 labels, `imgsz=640`, `conf=0.25`. Real browser scan of `samples/tomato_early_blight_wikimedia.jpg` returned `late_blight`; matching UI displayed Revus, 160 ml, ₹1,284, price observed `2026-12-06`.
- **Replacement / Candidate Scan**: Replaced the sample with `~/Downloads/image.webp`. The photo-quality check warned it looked overexposed; continued explicitly. Before scanning, result, management card, pack panel, price text, terms, and links were verified cleared. Browser prediction returned `late_blight`, matching CLI and disagreeing with expected `healthy`; the matching Revus example was displayed.
- **Replacement UI Defect / Fix**: First replacement check found the old Revus/price text remained in the hidden pack panel, though no stale details were visible. Updated `renderPackExample(null)` in `index.html` to clear text and remove stale links; rerun verified the panel hidden and all old text/links empty before the second scan.
- **Language / Labeled UI Fixtures**: Marathi and English both showed the late-blight card and saved-price date. A labeled `early_blight` UI fixture displayed Miravis Duo, 200 ml, ₹1,210, observed `2026-12-06`, in both languages. Labeled `healthy` and `inconclusive` fixtures showed no product, pesticide reference card, or price.
- **Phone-width / Screenshot**: At `390x1400`, the candidate result showed Revus `160 मिली · ₹1,284` and the `2026-12-06` price date; document width was `375px`, with no horizontal overflow. Screenshot is retained as a local session artifact and is not included in the repository.
- **Outcome**: Passed after the replacement-clear fix: candidate CLI/browser class agreement, original sample browser scan, matching pack mapping, Marathi/English cards, healthy/inconclusive no-price fixtures, and phone-width readability. Initial stale hidden DOM text check failed and passed after the fix. Physical-phone behavior was not tested.

## Model reliability spot check (2026-12-06)

- **Branch / Baseline**: `feature/farmer-guidance` at `706a8f8cd8a28be1b7e49495ef9e1415d1b56ee6`; worktree was clean before this report. No inference code or labels were changed.
- **Checkpoint Integrity**: `models/tomato10_best.pt`, 40,531,244 bytes; SHA-256 `9fc5c9f231f6368a9923675805b6f6fd088474f240b49dbe2c86b09e5f0a9961`, matching the value previously recorded in this file.
- **Label-map Check**: At upstream `Clzncy/cxy-tomato-yolo` commit `8d233ff529cf59dbcb50854cda691b55f84ae7db`, the repository tree contains no `.yaml` or `.yml` dataset file, so an upstream training-YAML comparison was unavailable. The checkpoint map was read locally; all 10 names matched the exact keys in `labels_mr.json` with no missing or extra keys. No class relabeling was performed.
- **Inference Settings**: Used the actual `.venv/bin/python predict_tomato.py --image ...` CLI on the untouched downloaded files. The CLI explicitly sets `device="cpu"`; `--conf` was omitted, retaining the default `0.25` threshold and `imgsz=640`. Temporary copies stayed in `/tmp/cropscreen-reliability` and were not committed.
- **Source Set Limitation**: Four distinct, explicitly captioned tomato-leaf photos were available from NC State Extension plant-pathology factsheets: two early-blight examples and two late-blight examples. A search of the NC State Extension catalog for “healthy tomato” found no publication; the general tomato-growing page found only a captioned fruit photo, not an independently labeled healthy leaf. Therefore this is a four-photo disease-only spot check, not the requested balanced six-photo set. Captions are extension source labels, not lab re-diagnoses of the particular photo files.

| Source label | Source image / page | Top CLI result (confidence) | Agreement |
| --- | --- | --- | --- |
| `early_blight` | [IMG_1301.JPG](https://content.ces.ncsu.edu/media/images/IMG_1301.JPG) — [Early Blight of Tomato](https://content.ces.ncsu.edu/early-blight-of-tomato) | `early_blight` (0.9482) | Yes |
| `early_blight` | [IMG_1302.jpeg](https://content.ces.ncsu.edu/media/images/IMG_1302.jpeg) — [Early Blight of Tomato](https://content.ces.ncsu.edu/early-blight-of-tomato) | `early_blight` (0.8581) | Yes |
| `late_blight` | [IMG_5808.jpg](https://content.ces.ncsu.edu/media/images/IMG_5808.jpg) — [Tomato Late Blight](https://content.ces.ncsu.edu/tomato-late-blight) | `early_blight` (0.9245) | No |
| `late_blight` | [IMG_5813.jpg](https://content.ces.ncsu.edu/media/images/IMG_5813.jpg) — [Tomato Late Blight](https://content.ces.ncsu.edu/tomato-late-blight) | `late_blight` (0.6322); secondary detection `bacterial_spot` (0.5151) | Yes (top result) |

- **Spot-check Summary**: Top-class agreement was `3/4` (both early-blight photos and one of two late-blight photos). `late_blight` was the top result on `1/4` source-labeled photos; it also appeared as a detection on `1/4`.
- **Separate User Candidate**: The user-provided local candidate, expected label `healthy`, returned `late_blight` (ID `2`) at confidence `0.9771`; this was kept separate from the four-photo source-labeled count. No fixtures were included in any count.

## Android LAN acceptance readiness (2026-12-06)

- **Starting State**: Inspected clean `feature/farmer-guidance` at `f1722b8ab207425a8999e868df98f27f158602db`. No source code, branch, or APK was changed. `main` and `mobile-feasibility` were left untouched.
- **APK / Android Project**: At this earlier checkpoint, `android/lan-demo` was absent from the checkout and no APK was found in the repository or local Downloads folder; `adb` was unavailable. The browser demo is not standalone Android inference.
- **LAN Server**: Reused the existing process from the project root: `.venv/bin/python app.py --host 0.0.0.0 --port 8000`. Confirmed it listens on all interfaces. The phone used the laptop's DHCP-assigned private LAN address at the time; the exact address is omitted from this public status.
- **Backend Smoke Checks (Laptop to its LAN address, not a phone)**: `GET /api/health` returned model present, 10 labels, `imgsz=640`, `conf=0.25`; original `samples/tomato_early_blight_wikimedia.jpg` returned HTTP `200` from `POST /api/photo-quality` with no warning and HTTP `200` from `POST /api/predict?crop=tomato` with `late_blight` (ID `2`, Marathi and English fields). These verify the current backend routes only, not Android APK compatibility or phone connectivity.
- **Physical Phone (User-Reported)**: Siddhu tested on a OnePlus 8T running Android 14. They reported internet off, Wi-Fi on, phone and laptop on the same private network, and no connection error. Camera capture, the Marathi screening flow, and replacement/second scan were reported successful with no error. The response did not include either exact Marathi class label or confirm the possible-finding wording, so those display details are not recorded as verified. This was the browser demo, not an APK; APK compatibility and installation remain untested. Photos are sent to the laptop and inference runs there; the laptop must stay on.
- **Model Reliability Limitation**: Remains unresolved. The separate spot check covered only four disease-labeled extension photos (3/4 top-class agreement), found no independently labeled healthy leaves, and the user-expected-healthy candidate still predicted `late_blight`; no threshold or labels were changed.

## Standalone Android inference feasibility (2026-12-06)

- **Branch / Preservation**: Created `android/offline-inference` from `feature/farmer-guidance` at `f1722b8ab207425a8999e868df98f27f158602db`. The pre-existing `STATUS.md` phone-evidence edit was preserved on this branch. `feature/farmer-guidance` and `main` were not changed; no inference code was edited and no retraining was attempted.
- **Existing ONNX Artifact**: Reused local ignored `models/tomato10_best.onnx` (80,405,203 bytes; SHA-256 `282ab66505cd9bf85b9985d3b3ba50bbf9d2e2deaa8ef1c21539099632fc6043`). ONNX Runtime Python `1.23.2` exposes CPU execution; input is float `[1,3,640,640]`, output is float `[1,14,8400]`, `end2end=False`, and export metadata reports `nms=False`.
- **Desktop Reference Comparison**: With `imgsz=640`, CPU, and default `conf=0.25`, Python `.pt` and ONNX produced the same `late_blight` class, confidence `0.9680`, and box `[0.53, 0.0, 3071.95, 3071.91]` on the known source-labeled early-blight sample. On the separate user-expected-healthy candidate, both returned `late_blight`, but confidence differed (`.pt`: `0.9771`; ONNX: `0.9947`) and boxes differed slightly. This is desktop parity evidence only; Android inference and full numerical parity are not verified. The known label disagreement remains unresolved.
- **Redistribution Hold**: The upstream repository has an MIT `LICENSE`, but its [README](https://raw.githubusercontent.com/Clzncy/cxy-tomato-yolo/8d233ff529cf59dbcb50854cda691b55f84ae7db/README.md) says the model was trained on PlantVillage data for academic use and describes the project as learning/research only. The exported ONNX metadata separately identifies `AGPL-3.0`. These notices do not establish that bundling the dataset-derived model in a distributable APK is permitted. The model was not copied into an APK; written redistribution authorization or a suitably licensed replacement model is required before packaging.
- **Android Build Environment / Outcome**: Java `11.0.33` is installed; Android SDK, Gradle, and ADB are absent, with 19 GB disk available. No Android project or APK exists. No SDK installation or APK build was started while model redistribution rights remain unresolved. No OnePlus standalone-inference test was performed; the previously reported LAN/browser test is not evidence of laptop-off Android inference.
- **Still Required**: Resolve model/PlantVillage redistribution terms; install a compatible Android build toolchain; implement ARM64 ONNX decoding/NMS and bundled UI data; build/sign APK; compare Android outputs to Python; then test with airplane mode on and the laptop switched off. The prior four-photo spot-check limitation and expected-healthy/`late_blight` disagreement remain in force.

## User-imported Android model scope (2026-12-06)

- **Updated Direction**: Per Siddhu, do not embed, upload, or redistribute the existing `.pt` or `.onnx` weights. Continue with a standalone Android app that lets the user import an ONNX model they are authorized to use, stores it privately on the device, and performs subsequent inference offline. Do not retrain.
- **Model Use Restriction**: No further inference tests on the existing model are being run while its applicable use terms remain unresolved. Previously recorded desktop results remain historical evidence only and do not establish redistribution permission.
- **Documentation**: Added `README.md` describing the licensing hold, expected imported-model tensor format, and the difference between the laptop/LAN demo and standalone Android inference.
- **Implementation Checkpoint**: Added a native Android app with ARM64-only ONNX Runtime CPU dependency, private ONNX import and signature/class-order validation, camera/gallery selection, local photo preprocessing and YOLO decoding/NMS, Marathi/English result and guidance display, offline quality hints and scheme cards, and no backend or `INTERNET` permission. Build verified below; runtime remains untested.
- **Toolchain**: Installed Android command-line tools, API 33 platform, Build Tools 33.0.2, and Platform Tools in the local Android SDK; generated a Gradle 7.6.4 wrapper after verifying its published SHA-256. Installed JDK 17 for the ONNX Runtime API.
- **First Build Attempt**: The initial Java 11 build failed because ONNX Runtime Android 1.23.2 classes use class-file version 61 while JDK 11 supports version 55. Installing JDK 17 resolved this; see the successful build verification below.
- **Build Verification (2026-12-06)**: With JDK 17 and Android SDK configured, `./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug` returned `BUILD SUCCESSFUL`. JUnit: 14 tests, 0 failures/errors/skips; Android lint: 0 errors, 3 warnings; debug APK assembled.
- **Current APK**: `android/offline-inference/app/build/outputs/apk/debug/app-debug.apk`, 21,041,366 bytes, SHA-256 `60f3bee3248c8ad42497c824deadd7f1eefb79323234f66d42cc83de2d70dc2c`. `apksigner verify --verbose` passed with the local Android debug signer. APK inspection found only `arm64-v8a` ONNX Runtime libraries, all three local JSON data assets, no `.onnx`/`.pt`/`.tflite` weights, and no `INTERNET` permission.
- **Not Yet Verified**: No Android device is connected (`adb devices -l` returned an empty device list). App launch, model import on-device, camera/gallery behavior, local inference, Android-vs-Python prediction parity, and OnePlus 8T airplane-mode/laptop-off acceptance have not been tested. The user must import a model they are authorized to use before inference is possible.
- **Still Pending**: Obtain an authorized compatible ONNX model, compare its Android predictions to Python, install and test on the OnePlus 8T with airplane mode on and laptop off, and record only observed device evidence. Model-reliability warnings remain unresolved. Changes and APK are local on `android/offline-inference`; no commit or push was made.
- **Acceptance Follow-up**: Added offline photo-quality assessment on a resized copy (blur ratio `<0.03`; dark/bright pixel fraction `>=25%` at grayscale `<=40`/`>=220`), with retake/continue controls, and a Marathi/English toggle for results, management guidance, and scheme summaries. `./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug` passed after these changes (14 unit tests, 0 failures; lint 0 errors). `adb devices -l` still lists no phone; the existing ONNX model has not been transferred or run.
- **License Gate**: Upstream at commit `8d233ff529cf59dbcb50854cda691b55f84ae7db` has an MIT [repository license](https://raw.githubusercontent.com/Clzncy/cxy-tomato-yolo/8d233ff529cf59dbcb50854cda691b55f84ae7db/LICENSE), but its [README](https://raw.githubusercontent.com/Clzncy/cxy-tomato-yolo/8d233ff529cf59dbcb50854cda691b55f84ae7db/README.md) says PlantVillage is academic-use and the project is learning/research only. The current [PlantVillage Hugging Face card](https://huggingface.co/datasets/mohanty/PlantVillage/raw/main/README.md) declares CC BY-SA 3.0, while the existing ONNX metadata records AGPL-3.0. This conflicting/incomplete chain does not conclusively establish rights for the derived weights or this particular personal demo. Siddhu explicitly said not to treat their response as legal authorization. Do not transfer or run the model until applicable rights are confirmed.
- **Physical Device Access**: After Siddhu's response, `adb devices -l` still listed no device. APK installation and no-model physical tests have not started; wait until the OnePlus 8T appears as an authorized ADB device.

## Submission checkpoint (2026-12-06)

- **Consolidation**: The Android source is on `android/offline-inference`, based on `feature/farmer-guidance`; `main` was an ancestor before submission. The browser demo and its previously recorded endpoint/browser checks are retained in the same history.
- **Android source/build**: Native Java source, Gradle wrapper/project, local quality checks, ONNX contract/decoding, and unit tests are included. `./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug` passed: 14 tests, 0 failures/errors/skips; lint 0 errors and 3 warnings.
- **APK**: A local-debug-signed ARM64 APK was built and verified. It contains ONNX Runtime and the three local JSON assets, but no model weights and no `INTERNET` permission. The APK has not been installed on a physical phone.
- **Unverified claims**: Standalone mobile inference, model import on-device, airplane-mode/laptop-off operation, and Android/Python prediction parity remain untested. Model accuracy is not validated; the small historical desktop spot check is not a validation study.
- **Model rights**: Applicable rights for the existing model remain unresolved. No model weights are committed or included in the APK; do not treat the prototype as a validated diagnostic tool.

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
