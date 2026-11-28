# LocalCanvas V16.2 Development Status

## Current baseline

- Branch: `fix/v16.1-core`
- Latest source commit: `2c53dff16d0c90c55df6f5fdf37914976abbaab3`
- Engine baseline: stable-diffusion.cpp `dee497f4df67786a24a30b46176ebc188f247192`
- Working environment: project-local Android SDK, NDK `27.2.12479018`, CMake `3.22.1`, Gradle `8.9`

## Completed in this session

- Added IP-Adapter and image-encoder asset categories plus public catalog entries and dependency lookup.
- Added persistent reference-image import storage; selected character reference is passed through `GenerationQueue` into the existing `nativeGenerateEx` IP-Adapter bitmap path.
- Added real depth/OpenPose preprocessor model catalog metadata and explicit failure messages; depth no longer falls back to a luminance proxy in the ControlNet preview path.
- Added per-scene multi-character region data (prompt, negative prompt, reference path, LoRA path/weight, normalized rectangle) with JSON round-trip and scene duplication.

- Installed the required Android SDK packages in `.android-sdk/` (platform-tools, Android 35, Build Tools 35.0.0, NDK 27.2.12479018, CMake 3.22.1).
- Verified the local SDK with `sdkmanager --sdk_root=.android-sdk --version` (22.0).
- Ran `testDebugUnitTest` successfully and built `app-debug.apk` successfully with the ARM64 native library.
- Added a project-local `LOCALCANVAS_ENABLE_VULKAN` CMake/Gradle switch, defaulting to ON.
- Built the real stable-diffusion.cpp ARM64 CPU path with `requireSdCpp=ON`.
- Packaged an engine-included debug APK.
- Verified APK ARM64 ELF architecture and JNI symbols.
- Expanded model-store results to expose every eligible Hugging Face file and every Civitai version/file with a direct HTTPS download URL.
- Replaced the unavailable native Canny preprocessing symbol with an in-app CPU Canny-style preview path.
- Applied the V16.1 navy/lavender UI tokens, 48dp touch targets, input/card surfaces, and accessibility labels.
- Added explicit Canny/Lineart/Scribble/SoftEdge/Depth control-image preview routing; OpenPose is rejected without a pose model.
- Confirmed GitHub Actions run `46129902303` passed the Vulkan link/inspection gate.
- Confirmed Actions run `46133822927` built commit `252f251014192ea6c348b03f3349a5993347a25b` with Vulkan checks and APK SHA-256 `f19e127bc8f13d24753bc46e28d0b4bcc67bea2773b6782ff8deabca32cecc39`.
- Confirmed no ADB device is connected; physical-device inference remains unverified.

## V16.2 incremental verification (2026-11-28)

- Corrected the invalid MiDaS catalog URL after a real HTTP check; MiDaS Small ONNX now returns HTTP 200.
- Corrected OpenPose metadata and dependency from an incorrect ONNX label to the actual PTH weights; HTTP 200 confirmed.
- Persisted the selected IP-Adapter reference image path and strength across app restarts.
- `:app:compileDebugJavaWithJavac`, `:app:testDebugUnitTest` (24 tests), `:app:lintDebug`, and `:app:assembleDebug`: PASS.
- New local APK SHA-256: `AB413A5F2F4938D5E201F76843A96544C397BCBE0BA60E779B3809DF068A0F14`.
- APK contains `lib/arm64-v8a/liblocalcanvas_native.so`; this confirms packaging, not Vulkan runtime inference.
- No physical Android device or connected GPU runtime was available, so model download, IP-Adapter output, Depth/OpenPose inference, Vulkan execution, and independent regional generation remain unverified.
- GitHub Actions V16.2 run `46145415640` passed the full stable-diffusion.cpp ARM64 build, JNI, Vulkan linkage, APK archive, and SHA-256 gates for commit `8d62f3d88cd4d8f4edb6d102e4a4bc8c74d5c835`.
- Actions APK SHA-256: `6f95ab752abb8bd56312a693e95cb1264049cb47edeff1456aece55daf11387b`.
- Actions artifact: [localcanvas-v16.2-native-arm64-debug](https://github.com/deca19/LocalCanvas/actions/runs/46145415640/artifacts/15264250342).
- Added a safe CPU retry for Vulkan compute failures and disabled Flash Attention/Direct Conv on fallback; failed native contexts are invalidated before retry.
- Diagnostic reports now persist under app files, publish to Downloads, and open the Android share sheet.
- Actions run `46148836174` passed the real C++/JNI/Vulkan build for commit `0677db5e4130f22fc1e751ee4fd050228d3b5089`.
- Latest Actions APK SHA-256: `49d9df66081b7ce4286589402c23fe90cb5378e0c7fb9c323835a201355905f5`.

## V16.2 UI feedback pass (2026-11-28)

- Applied the second image-studio review to the real Android source: 48dp advanced-settings target, dynamic expanded/collapsed accessibility description, FIT_CENTER preview, empty-preview guidance, user-facing generation errors with technical details retained in diagnostics, separated model card fields, explicit install/delete labels, and 8dp action spacing.
- Local verification passed: `:app:compileDebugJavaWithJavac`, `:app:testDebugUnitTest`, `:app:lintDebug`, and `:app:assembleDebug`.
- Local APK SHA-256: `CA3F1AACDF0E66A10F40CC55693ADDF079618E904FCE4E2FBE46E46DB17245D1`.
- This is compile/package evidence only; no physical-device or runtime GPU validation was performed.

## V16.2 third UI pass (2026-11-28)

- Removed the duplicate header generation action so the generation screen has one authoritative generation button and one shared enabled/cancel state.
- Added an active-model summary with installation status and screen-width-aware spacing preparation; widened sampler and scheduler controls to 48dp.
- Local APK verification passed after the change; runtime device validation remains intentionally excluded.

## Resume point

1. Install the APK on a physical ARM64 device when available; physical-device inference and GPU execution remain unverified.
2. If a device is connected, install the APK and verify model installation plus one SD 1.5 generation with Vulkan and CPU fallback.
3. Add an ONNX Runtime/NCNN/TFLite preprocessor implementation and extend the native engine contract for multi-reference and regional conditioning; do not label the current data model as independent regional generation.
4. Keep runtime/model/device evidence separate from compile-time evidence in the reports.

## V19.0 continuous development (2026-11-28)

- Native engine hardening: generation-state RAII cleanup now covers early validation and Java-exception paths, and VAE tiling is no longer incorrectly mapped to Direct Conv. This reduces false "already running" lockouts and avoids enabling an unrelated backend-sensitive optimization.
- Local commit: `6f0b0ac3a8c2c2adc689bede176873381f7988be`; remote source update: `7f72a16e8862b9d72c8cda5617130e7b872aab18`.
- Latest local verification: Java compile, 25 unit tests, lint, ARM64 CMake/native build, and APK assembly PASS.
- Latest local APK SHA-256: `79EF9DD876B7DD95737A8F68873BDFBEA5E745DF4EF627B07F096B6DA8FE5AA2`.
- This verifies compilation and packaging only; CLIP/model/Vulkan runtime generation remains unverified because physical-device testing is excluded.

- Added real wide-screen generation workspace split at 600dp+: preview column and settings column; phones retain one-column layout.
- Added cursor-range prompt autocomplete, installed-model switching from the generation screen, adaptive 2/3/4-column gallery, horizontal suggestion tags, and preview restore request guards.
- Model deletion now selects an actually installed checkpoint replacement instead of assuming `sd15`.
- Latest local verification: Java compile, 24 unit tests, lint, ARM64 CMake, and APK assembly PASS.
- Latest local APK SHA-256: `E19EE9E84BC02BEBB431B709C8C74A67DDE4C851319E9A1FC6D3DFA81FB1CC3D`.
- Runtime image generation, Vulkan execution, and physical-device checks remain unverified by design.
- Dependency installation now warns about missing prerequisites without blocking the target download; a new `ModelDependencyTest` covers IP-Adapter, Depth, OpenPose, and unknown-model dependency mappings.


