# LocalCanvas V16.2 Test Report

## 2026-11-28 V16.2 execution

- `:app:compileDebugJavaWithJavac`: PASS.
- `:app:testDebugUnitTest`: PASS (24 tests).
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS, including ARM64 CMake/native packaging.
- `ControlNetPreprocessorRegistryTest`: PASS after aligning OpenPose with its actual PTH asset.
- Model endpoint HEAD checks: PASS for IP-Adapter SD1.5, MiDaS Small ONNX, and OpenPose PTH.
- APK ARM64 archive inspection: PASS (`lib/arm64-v8a/liblocalcanvas_native.so`).
- Real model download, native image generation, device installation, Vulkan runtime, and GPU checks: NOT RUN; no physical Android device is connected.
- GitHub Actions run `46145415640`: PASS for Java, resources, C++, JNI, JUnit, Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK archive, and SHA-256.
- Actions APK SHA-256: `6f95ab752abb8bd56312a693e95cb1264049cb47edeff1456aece55daf11387b`.
- Actions run `46148836174`: PASS for real stable-diffusion.cpp C++/JNI compilation, Vulkan linkage, ARM64 ELF, JNI symbols, APK packaging, and SHA-256.
- Latest Actions APK SHA-256: `49d9df66081b7ce4286589402c23fe90cb5378e0c7fb9c323835a201355905f5`.
- CPU fallback regression coverage: source-level retry path verified by the real Actions compile; physical Vulkan failure and runtime image generation remain untested without a device.

## 2026-11-28 execution

- Gradle unit tests: PASS as part of `testDebugUnitTest`.
- Android lint: PASS (`lintDebug`).
- Resource/Java compilation: PASS.
- Engine-enabled CPU native compilation: PASS.
- APK packaging: PASS.
- APK archive/ARM64/JNI inspection: PASS.
- Incremental Java compilation after model-store/Canny/UI changes: PASS.
- GitHub Actions V16.1 Vulkan link/inspection gate: PASS (`46129902303`).
- GitHub Actions V16.1 latest-source build for commit `252f251014192ea6c348b03f3349a5993347a25b`: PASS (`46133822927`).
- Actions APK archive, ARM64 ELF, JNI, Vulkan linkage, and SHA-256 checks: PASS.
- Model download and real image generation: NOT RUN; no Android device and no model were available.
- Vulkan runtime and Galaxy S26 Ultra checks: NOT RUN.

| 테스트 클래스 | 검증 항목 | 상태 | 비고 |
|---|---|---|---|
| `DownloadValidatorTest` | Content-Range, GGUF v1-3 정상/손상, SafeTensors 경계/shape/중첩 `data_offsets` 거부 | PASS | `testDebugUnitTest` |
| `ModelManagerAtomicReplaceTest` | 원자 교체, 누락 시 기존 모델 보존 | PASS | `testDebugUnitTest` |
| `ModelManagerHttpIntegrationTest` | `ServerSocket` 기반 HTTP 200, 206 재개, 416 재시작, ETag 변경 재시작, SHA-256 불일치 거부 | PASS | `testDebugUnitTest` |
| `GenerationQueueTest` | 순차 소비, `ModelLeaseManager` 읽기/쓰기 락 경합 차단 | PASS | `testDebugUnitTest` |
| `StorageAndStudioTest` | 임시 파일 정리, 대기열 일시정지/순서변경/취소 | PASS | `testDebugUnitTest` |
| ZIP/Wrapper 무결성 | ZIP 및 `gradle-wrapper.jar` 검사 | `PASS` | `unzip -t` 실행 완료 |
| Gradle 실행 | Wrapper 시작 | `PASS` | 프로젝트 로컬 Gradle 8.9 |
| Java/리소스/C++/JNI/Unit/Lint | 실제 실행 | `PASS` | 엔진 포함 로컬 검증 완료; Vulkan runtime은 별도 |
| APK/SD1.5/Vulkan/LoRA | 실제 런타임 | `BLOCKED` | 설치 APK 및 Galaxy S26 Ultra 필요 |

## 2026-11-28 UI feedback regression pass

- `:app:compileDebugJavaWithJavac`: PASS
- `:app:testDebugUnitTest`: PASS (25 tests)
- `:app:lintDebug`: PASS
- `:app:assembleDebug`: PASS
- APK SHA-256: `CA3F1AACDF0E66A10F40CC55693ADDF079618E904FCE4E2FBE46E46DB17245D1`
- Physical-device and runtime GPU checks: NOT RUN.

## V19.0 continuous development pass

- Native engine regression pass: RAII generation gate cleanup and VAE-tiling/Direct-Conv separation: PASS (ARM64 CMake build).
- `:app:compileDebugJavaWithJavac`: PASS
- `:app:testDebugUnitTest`: PASS (25 tests)
- `:app:lintDebug`: PASS
- `:app:assembleDebug`: PASS
- APK SHA-256: `79EF9DD876B7DD95737A8F68873BDFBEA5E745DF4EF627B07F096B6DA8FE5AA2`
- Physical-device/Vulkan runtime generation: NOT RUN by instruction.

- Adaptive generation workspace, cursor autocomplete, model switching, adaptive gallery, and safe model replacement: source implemented.
- `:app:compileDebugJavaWithJavac`: PASS
- `:app:testDebugUnitTest`: PASS (24 tests)
- `:app:lintDebug`: PASS
- `:app:assembleDebug`: PASS
- APK SHA-256: `E19EE9E84BC02BEBB431B709C8C74A67DDE4C851319E9A1FC6D3DFA81FB1CC3D`
- Physical-device/Vulkan runtime generation: NOT RUN.
- `ModelDependencyTest`: PASS — explicit IP-Adapter, Depth, OpenPose, and unknown-model dependency behavior.

## 2026-11-28 third UI pass

- Duplicate generation action removed: PASS (source review)
- Active model/status summary: PASS (Java compilation and lint)
- `:app:compileDebugJavaWithJavac`: PASS
- `:app:testDebugUnitTest`: PASS (24 tests)
- `:app:lintDebug`: PASS
- `:app:assembleDebug`: PASS
- APK SHA-256: `0EC62FE9C7E53E1F7DE27DF7C9CEF0D55384EBCD1FD7DE34DD0CCE1055E892B2`


