# CropScreen

CropScreen is a tomato-leaf screening prototype. A model result is a possible
finding, not a confirmed diagnosis or an automatic treatment recommendation.

## Laptop/browser demo

The browser demo sends the selected photo to the laptop on the same private
network; inference runs on the laptop. It is not standalone Android inference.
See [STATUS.md](./STATUS.md) for the latest launch and test record.

## Android offline app

The Android prototype implements a local ONNX Runtime inference path for ARM64
CPUs and has no backend or `INTERNET` permission. It does not contain model
weights: users must import an ONNX model they are authorized to use. The app
accepts only the CropScreen YOLO detection contract:

- float32 input `[1,3,640,640]` in RGB NCHW order;
- float32 output `[1,14,8400]` in center-x, center-y, width, height, then ten
  class-score channels;
- ONNX `names` metadata in the exact class order in `labels_mr.json`;
- confidence threshold `0.25`, class-aware NMS IoU threshold `0.70`.

The app copies an imported model into its private app storage and validates its
tensor shapes and class-name metadata before enabling scans. It bundles only
the tracked labels, management-card and scheme JSON files.

Before inference, the app checks a resized copy (maximum edge 640 px) for
capture-quality hints: blur score below `0.03`, or at least `25%` very dark
pixels (`<=40`) or very bright pixels (`>=220`). These provisional warnings
offer retake or continue; the original photo remains the inference input. The
results, guidance and scheme summaries can be toggled between Marathi and
English.

### Validation status

The Android source built successfully on 2026-12-06. The debug build passed 14
unit tests; Android lint reported 0 errors and 3 warnings. The APK is signed
with a local debug key, includes ARM64 ONNX Runtime and the local JSON data,
and excludes model weights and the `INTERNET` permission.

**Standalone mobile inference remains untested.** The APK has not been
installed or run on a phone; model import, on-device inference, and offline
acceptance are unverified. **Model accuracy is not validated.** The prior
desktop spot check was small and included disagreements; it is not evidence of
real-world accuracy or Android/Python parity.

### Build and install

With Android SDK API 33 and JDK 17 installed (required by the ONNX Runtime
1.23.2 Java API):

```sh
cd android/offline-inference
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is signed with Gradle's local debug key for sideload testing. It
is not a release-signing credential. An authorized compatible ONNX model must
be imported in the app before a scan can run.

### Model licensing

The existing local `models/tomato10_best.pt` and
`models/tomato10_best.onnx` are not distributed by this project. The upstream
repository's [license](https://raw.githubusercontent.com/Clzncy/cxy-tomato-yolo/8d233ff529cf59dbcb50854cda691b55f84ae7db/LICENSE)
is MIT, while its [README](https://raw.githubusercontent.com/Clzncy/cxy-tomato-yolo/8d233ff529cf59dbcb50854cda691b55f84ae7db/README.md)
describes PlantVillage as academic-use and the project as learning/research
only. The current [PlantVillage dataset card](https://huggingface.co/datasets/mohanty/PlantVillage/raw/main/README.md)
declares CC BY-SA 3.0; the exported ONNX metadata identifies AGPL-3.0.
These notices do not conclusively establish the licensing chain for this
specific model or whether this particular personal demo is permitted.
Redistribution is disabled, and the existing model must not be transferred or
used until applicable local-use rights are confirmed. Import only a model whose
license permits your intended use.

The model's reliability is also unresolved: see the reliability spot-check
record in [STATUS.md](./STATUS.md).

Android dependency notices are in
[android/offline-inference/THIRD_PARTY_NOTICES.md](./android/offline-inference/THIRD_PARTY_NOTICES.md).
