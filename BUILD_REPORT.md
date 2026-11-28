# LocalCanvas V16.2 Build Report

## 2026-11-28 V16.2 incremental verification

- `:app:compileDebugJavaWithJavac`: PASS.
- `:app:testDebugUnitTest`: PASS (24 tests).
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS; ARM64 CMake/native step completed.
- APK: `app/build/outputs/apk/debug/app-debug.apk` (1,028,561 bytes).
- APK SHA-256: `AB413A5F2F4938D5E201F76843A96544C397BCBE0BA60E779B3809DF068A0F14`.
- APK package: `com.localcanvas.app`, version `1.6.2`, target SDK 35.
- APK archive contains `lib/arm64-v8a/liblocalcanvas_native.so`.
- Verified public model endpoints: IP-Adapter SD1.5 (HTTP 200), MiDaS Small ONNX (HTTP 200), OpenPose PTH weights (HTTP 200).
- No Android device is connected; model download, image generation, Vulkan runtime, and Galaxy S26 Ultra checks remain unverified.

## V16.2 changes

- Replaced the invalid MiDaS catalog URL with a reachable MiDaS v2.1 Small ONNX file.
- Corrected OpenPose catalog metadata from ONNX to the actual PTH asset and updated its dependency ID.
- Restored the selected reference image path and strength across app restarts.
- Kept OpenPose runtime explicitly blocked until an Android-compatible preprocessor is bundled.
- GitHub Actions V16.2 run `46145415640` for commit `8d62f3d88cd4d8f4edb6d102e4a4bc8c74d5c835`: PASS.
- Actions APK SHA-256: `6f95ab752abb8bd56312a693e95cb1264049cb47edeff1456aece55daf11387b`.
- Actions verified ARM64 ELF/JNI/Vulkan artifact: [localcanvas-v16.2-native-arm64-debug](https://github.com/deca19/LocalCanvas/actions/runs/46145415640/artifacts/15264250342).
- Actions run `46148836174` for commit `0677db5e4130f22fc1e751ee4fd050228d3b5089`: PASS after the CPU fallback and diagnostics-share fixes.
- Actions APK SHA-256: `49d9df66081b7ce4286589402c23fe90cb5378e0c7fb9c323835a201355905f5`.
- Latest Actions artifact: [localcanvas-v16.2-native-arm64-debug](https://github.com/deca19/LocalCanvas/actions/runs/46148836174/artifacts/15265685014).

## 2026-11-28 local verification

- `testDebugUnitTest lintDebug assembleDebug`: PASS.
- Real stable-diffusion.cpp ARM64 CPU native compile: PASS (`dee497f4df67786a24a30b46176ebc188f247192`).
- Engine-included `:app:assembleDebug`: PASS with `-PrequireSdCpp=ON -PenableVulkan=OFF`.
- APK size: 59,800,998 bytes.
- APK SHA-256: `CF60064BDA76716BA307D48FAB9F13EAE43AB0C5F27D9168BFF12FDB516BECAD`.
- ELF check: `ELF64`, `AArch64`; JNI symbols for generation, upscaling, and Canny entrypoint present.
- Physical device check: BLOCKED; `adb devices` reported no connected device.
- Vulkan local check: BLOCKED; Windows environment has no `glslc`. Default project setting remains Vulkan ON and CI remains the authoritative Vulkan gate.
- GitHub Actions V16.1 run `46129902303`: PASS, including the Vulkan link/inspection step. [Run log](https://github.com/deca19/LocalCanvas/actions/runs/46129902303)
- Incremental Java verification after V16.1 changes: PASS (`:app:compileDebugJavaWithJavac`).
- GitHub Actions run `46133822927` for commit `252f251014192ea6c348b03f3349a5993347a25b`: PASS, including Vulkan linkage and APK verification.
- Actions APK SHA-256: `f19e127bc8f13d24753bc46e28d0b4bcc67bea2773b6782ff8deabca32cecc39`.
- Actions APK artifact: [localcanvas-v16.1-native-arm64-debug](https://github.com/deca19/LocalCanvas/actions/runs/46133822927/artifacts/15259735522).

## Changes

- `versionCode 154`, `versionName 1.5.4`.
- Verified Gradle wrapper JAR restored; `unzip -t` passed.
- Removed `unitTests.returnDefaultValues`.
- Pinned stable-diffusion.cpp to valid upstream commit `dee497f4df67786a24a30b46176ebc188f247192`.
- Connected LoRA entries to the official `sd_opt_set_loras` API.
- Added version/file-level store entries without fabricating URLs; only direct HTTPS file URLs are surfaced.
- Added CPU Canny-style preprocessing for preview/control-image preparation because the pinned public C API does not export `sd_preprocess_canny`.

## Executed evidence

- Source ZIP integrity: PASS.
- Wrapper JAR integrity and `GradleWrapperMain`: PASS.
- `./gradlew --version`: wrapper starts, then is BLOCKED by sandbox `Network is unreachable` while downloading Gradle 8.9.
- Local Android SDK/NDK/CMake build: BLOCKED because the Android toolchain is not installed.

## CI gate

The V15.4 workflow runs Java/resource compilation, lint, JUnit, ARM64 native compilation, APK assembly, ELF/JNI/Vulkan checks, and uploads logs with `if: always()`. APK upload is allowed only after all gates pass.

## V19.0 continuous development APK

- Result: PASS
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `E19EE9E84BC02BEBB431B709C8C74A67DDE4C851319E9A1FC6D3DFA81FB1CC3D`

## Latest local incremental APK

- Date: 2026-11-28
- Result: PASS
- Tasks: `:app:compileDebugJavaWithJavac :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `CA3F1AACDF0E66A10F40CC55693ADDF079618E904FCE4E2FBE46E46DB17245D1`

## Third UI pass APK

- Result: PASS
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `0EC62FE9C7E53E1F7DE27DF7C9CEF0D55384EBCD1FD7DE34DD0CCE1055E892B2`


