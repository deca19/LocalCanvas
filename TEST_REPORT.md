# LocalCanvas V16.1 Test Report

## 2026-12-03 — CI hosted-runner timeout safeguards

- The latest hosted run did not reach APK verification; its cancelled state is recorded explicitly rather than counted as a pass.
- Local regression tests remain the verification source for the backup checksum change.

## 2026-12-03 — Backup checksum verification

- `:app:testDebugUnitTest`: `PASS`; backup checksum determinism and tamper detection regression coverage passed.
- Lint and ARM64 APK packaging passed locally.
- Hosted Actions reruns did not reach the compile step because the runner stopped updating during setup; this is not reported as a passing CI verification for this commit.

## 2026-12-03 — Persistent diagnostic report storage

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- Lint, FileProvider resource processing, ARM64 native build, and APK packaging passed locally.
- Actions [46928554949](https://github.com/deca19/LocalCanvas/actions/runs/46928554949): `PASS`; APK artifact `15633621320` and official SHA-256 `f11603f4b8e2f27992b8367f093b90eeda4ba65292db0a9c697ac3ca036cb16a`.

## 2026-12-03 — Atomic Gallery MediaStore export

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- Lint, ARM64 native build, MediaStore export code, and APK packaging passed locally.
- Actions [46926472358](https://github.com/deca19/LocalCanvas/actions/runs/46926472358): `PASS` — 214 tests, 0 failures, 0 errors, 0 skipped.
- Official CI APK SHA-256: `44dba0106e2eb7e0cc8c935b648c4d50c4e2260b3d423c8ab70dd3d010704be3`.

## 2026-12-03 — File-based diagnostic report sharing

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- Lint, ARM64 native build, FileProvider manifest/resource processing, and APK packaging passed locally.
- Actions [46923972444](https://github.com/deca19/LocalCanvas/actions/runs/46923972444): `PASS` — 214 tests, 0 failures, 0 errors, 0 skipped.
- Official CI APK SHA-256: `5f7f7f47efdd90a1c0e9376af7dc41066a8aa69c8e32e0cfe4b538d09b594d6e`.

## 2026-12-03 — One-tap dependency installation and integrity revalidation

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- New coverage verifies that missing model dependencies are ordered before the parent model in the installation plan.
- Actions [46921300622](https://github.com/deca19/LocalCanvas/actions/runs/46921300622): `PASS` — 214 tests, 0 failures, 0 errors, 0 skipped; ARM64/JNI/Vulkan/APK checks passed.
- Official CI APK SHA-256: `d91eed83f3504e5f0b1b571246ebcddc563bc4fe0189491484640429cc0a52ca`.

## 2026-12-03 — JNI conditioning range validation

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug` and `:app:assembleDebug`: `PASS` with ARM64 native CMake.
- Actions [46915179889](https://github.com/deca19/LocalCanvas/actions/runs/46915179889): `PASS` — 212 tests and ARM64/JNI/Vulkan/APK checks.
- Official CI APK SHA-256: `b2ff0884eca25868590f1b2a5615129f71000ac87062f43db5832ca5b9f190cc`.

## 2026-12-03 — Preserve multi-ControlNet strengths

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- New assertions cover LoRA weights, multi-ControlNet strengths, and IP-Adapter reference strengths after JSON persistence restore.
- Actions [46912774000](https://github.com/deca19/LocalCanvas/actions/runs/46912774000): `PASS` — 212 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK SHA-256: `45D1C9BE54D41EF5E8B9FB1715F9F63CB39CBF9BD7FB3DB2A9C8257B8A01DFBB`.

## 2026-12-03 — Installed model favorite filter

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug` and `:app:assembleDebug`: `PASS` with ARM64 native CMake.
- Actions [46910426056](https://github.com/deca19/LocalCanvas/actions/runs/46910426056): `PASS` — 212 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK SHA-256: `645BB5606113FAB5E8B269166F86D57C662062D5DEF918E323EEB8BD77AF6625`.

## 2026-12-03 — Installed asset favorites

## 2026-12-03 — Installed asset favorites

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug` and `:app:assembleDebug`: `PASS` with ARM64 native CMake.
- Actions [46907634881](https://github.com/deca19/LocalCanvas/actions/runs/46907634881): `PASS` — 212 tests, ARM64/JNI/Vulkan/APK checks, and artifact upload.
- CI APK SHA-256: `D5956C773B184EAC0506369D7A51BA8C411BE094B4FD390CB604708908BC7CE4`.
- Physical-device UI and real model inference were not claimed.

## 2026-12-02 — Persistent model-store favorites

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug` and `:app:assembleDebug`: `PASS` with ARM64 native CMake.
- Favorite persistence is implemented in app preferences; no physical-device UI test was claimed.
- Actions `46904081869` passed the full CI suite after the stale run was cancelled and rerun.
- CI APK SHA-256: `70d141b919a6ce05f9cc8af85266cc2941f6c432747e62bb5ad91bc7dad370a`.

## 2026-12-02 — Model-store display and filter regression

- `:app:testDebugUnitTest`: `PASS` — 106 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug`: `PASS`.
- `:app:assembleDebug`: `PASS` with ARM64 native CMake.
- New coverage verifies kind-compatible model file extensions and rejects preview/archive/config assets.
- Real model inference and physical-device behavior remain unverified.
- Actions `46901434140` independently passed the full 212-test CI suite and ARM64/JNI/Vulkan/APK checks.
- CI APK SHA-256: `b1b5f80838b31936244f599b7fbb0cc46693629221e4a2c5153fb340fb082508`.

## 2026-11-30 — Actions 46435897631

- Result: `PASS` — Java/resources, unit tests, Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload.
- Source: `4dc14b13ae1b10213f60b2a116a56c8286065612`.
- APK SHA-256: `e8fa9226fac1dc6d3a5b43a3d7f7aecace092c0e2f632615beb55bcf785ce02d`.
- Artifact: `localcanvas-v16.1-native-arm64-debug`, ID `15388930404`.

## 2026-11-30 — Local regression verification

- `:app:testDebugUnitTest`: `PASS` — 105 tests, 0 failures, 0 errors, 0 skipped.
- `:app:lintDebug`: `PASS`.
- `:app:assembleDebug`: `PASS`; ARM64 native CMake and APK packaging included.
- APK SHA-256: `962F20D4CA0B58919A6F92760B8B46FD2FDDD1A6413FECE05DFDE5CE238C4D63`.
- Real IP-Adapter/ControlNet model execution and physical-device Vulkan behavior remain unverified.

## 2026-11-30 — GitHub Actions LoRA integrity APK

- Actions: `46409972995` — `PASS`.
- Verified Java/resources/C++/JNI, unit tests, Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload.
- Remote APK SHA-256: `f4181e7374afe2c90813061a528e88682d99dc7137619d12f7638a6c56dd79f8`.
- Artifact: `localcanvas-v16.1-native-arm64-debug`, ID `15375695236`.

## 2026-11-30 — LoRA manifest integrity APK

- Command: `:app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `PASS` — Java compilation, Lint, ARM64 CMake, and APK packaging.
- APK SHA-256: `462A02FDDCC8BE4243C94185715605445C218E2BC56B3482B534F450A55F86FB`.
- LoRA unit test with standalone and ZIP manifest hashes: `PASS`.

## 2026-11-30 — LoRA external trainer configuration APK

- Command: `:app:testDebugUnitTest --tests com.localcanvas.app.LoraTrainingProjectTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `PASS` — LoRA manifest, sidecar caption, trainer config, ZIP package, Java compilation, Lint, ARM64 native CMake, and APK packaging.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `0075624C97177891337BAFF8DA9D77985F56500EE3BABB44B7D6CEC22391C867`
- Not claimed: external trainer execution, native LoRA optimization, `.safetensors` creation, or physical-device inference.

# 2026-11-30 대기열 UI metadata

- 대기열 예약 시각·우선순위 표시 변경을 포함한 Actions `46406278024`가 Java/resources/C++/JNI, 단위 테스트, Lint, ARM64/Vulkan, APK 검증을 통과했다.
- CI APK SHA-256: `867335A7D272277E224D8F3125E1ABBDDF1299CE418EB47AA90EE29486CC56AE`.

# 2026-11-30 생성 우선순위

- `GenerationQueueTest`에서 우선순위 범위 보정과 JSON round-trip을 통과했다.
- `:app:testDebugUnitTest --tests com.localcanvas.app.GenerationQueueTest :app:lintDebug :app:assembleDebug` — PASS.
- GitHub Actions `46404237314` passed full Java/resources/C++/JNI, unit-test, Lint, ARM64/Vulkan, and APK verification.
- CI APK SHA-256: `C96FE48DEF95468C3FB36C42126027C966108B95C4A9C5BCB1C4B1FCF7C3A7E0`.

# 2026-11-30 생성 예약 대기열

- `GenerationQueueTest`에서 예약 시각 JSON round-trip을 통과했다.
- `:app:testDebugUnitTest --tests com.localcanvas.app.GenerationQueueTest :app:lintDebug :app:assembleDebug` — PASS.
- GitHub Actions `46402262025` passed the full Java/resources/C++/JNI, unit-test, Lint, ARM64/Vulkan, and APK verification workflow.
- CI APK SHA-256: `27F599C60A272D84F8FEF5A80C85AA64D288671F1D1B5C98216FDF265681BB3B`.
- 예약 기능은 앱 내부 대기열에서만 검증했으며 OS 절전·실기기 백그라운드 실행은 검증하지 않았다.

# 2026-11-30 GIF animation export

- `AnimatedGifEncoderTest` passed for GIF89a output, multi-frame block structure, 3-3-2 palette mapping, and trailer.
- `:app:lintDebug` passed.
- `:app:assembleDebug` passed with ARM64 native libraries.
- Local APK SHA-256: `B0D45AF8A9A62D3442CB7476F176EE34EF8113DB70E6D0D17F8647F9F7F38C82`.
- GitHub Actions `46400057465` passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64 ELF/Vulkan checks, and APK packaging.
- CI APK SHA-256: `691F56D28AF1BFD2D5D0A6EF4046CD331E1E454DC88CF2102C7CDE683665941B`.
- CI artifact: `localcanvas-v16.1-native-arm64-debug`.
- No AI video, audio, speech, or physical-device verification is claimed.

# 2026-11-30 ControlNet/IP-Adapter restore-state guard APK

- `GenerationQueueTest`에 고아 ControlNet 메타데이터 및 IP-Adapter 배열 불일치 거부 테스트를 추가했다.
- 로컬 `:app:testDebugUnitTest`와 `:app:lintDebug`가 성공했다.
- GitHub Actions `46391772372`가 Java/resources/C++/JNI 컴파일, 단위 테스트, Lint, ARM64/Vulkan 검사, APK 패키징을 통과했다.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `B53D3416E333BBD2F093F1EB9CD4EF27F7DC3D8F0D2774BB13CFF2B18802CA11`.
- 실기기 추론과 실제 LoRA/ControlNet 모델 결과는 검증하지 않았다.

# 2026-11-30 LoRA array-state guard APK

- `GenerationQueueTest`에 LoRA 경로/강도 null 불일치 복원 상태 거부 회귀 테스트를 추가했다.
- GitHub Actions `46390112088`이 Java/resources/C++/JNI 컴파일, 단위 테스트, Lint, ARM64/Vulkan 검사, APK 패키징을 통과했다.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `0122EEE9AF50958DFC9055B00F382F2F6A4C1A8A2CCB059BF75D03F503965F63`.
- 실제 기기 추론과 실제 LoRA 모델 결과는 검증하지 않았다.

# 2026-11-30 LoRA persistence regression APK

- Added round-trip assertions for model architecture and LoRA architecture metadata.
- Local `:app:testDebugUnitTest --tests com.localcanvas.app.GenerationQueueTest` passed with 20 tests.
- GitHub Actions `46388007371` passed compilation, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `FFE422EAFDCF8D5D883BD26DE0EF2B7FA48077A8809FCA6863147A51F50AFE38`.
- This is metadata and build verification; physical-device or real model inference is not claimed.

# 2026-11-30 restored LoRA compatibility APK

- LoRA architecture metadata persists with queued jobs and is checked after restore before the native boundary.
- Local `:app:testDebugUnitTest`, `:app:lintDebug`, and `:app:assembleDebug` passed.
- GitHub Actions `46385676435` passed Java/resources/C++/JNI compilation, Lint, ARM64/Vulkan checks, and APK packaging.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `B3A3CC43DA23C40CAEA3D1EE4625624531C15D2FC453C20D75C940F78CCE7CBB`.
- This verifies queue persistence and compatibility rejection; real LoRA model inference is not claimed.

# 2026-11-30 LoRA pre-JNI structure validation APK

- Active LoRA files are structurally validated off the UI thread immediately before queue submission.
- GitHub Actions `46383644166` passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `85AD30F7BC5BC656525F4C733DF17F8B2F4D8B9A57AB9DA6DE1D3D138A8D15AC`.
- Real LoRA model loading and image-generation behavior remain unverified.

# 2026-11-30 AI upscaler integrity APK

- The editor validates the selected ESRGAN model immediately before `nativeUpscale` and rejects a null native result.
- Local unit tests, Lint, ARM64 native build, and APK packaging passed.
- GitHub Actions `46381961561` passed all configured checks and uploaded `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `CDC7AE4FE3D3E64B4E6E7F076A6D39583F754EA505CAFFFD846E1901F45D0B3C`.
- Physical-device inference and real ESRGAN quality are not claimed.

# 2026-11-30 ControlNet vision preprocessor wiring APK

- Single and multi-ControlNet Depth/OpenPose preparation now resolves and validates the installed MiDaS/OpenPose model before preprocessing.
- Local `:app:testDebugUnitTest`, `:app:lintDebug`, and `:app:assembleDebug` passed with ARM64 native output.
- GitHub Actions `46380021858` passed Java/resources/C++/JNI compilation, Lint, ARM64/Vulkan checks, and APK packaging.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `13D002552FECF8BD1111449DB925A92C1C6BC25EE03A3265B3E729DCB3C8571C`.
- This does not claim physical-device inference or full multi-person OpenPose parity.

# 2026-11-30 DGL model-family guard APK

- IP-Adapter and multi-ControlNet DGL entry points now require an SD 1.x checkpoint family; SDXL/FLUX models are rejected before queue submission instead of being sent to an SD1 graph.
- Added model-family regression coverage.
- Full `:app:testDebugUnitTest` passed: 80 tests, 0 failures, 0 errors.
- GitHub Actions `46376763880` passed Java/resources/C++/JNI compilation, Lint, ARM64/Vulkan checks, and APK packaging.
- APK: `.ci-artifacts-46376763880-apk/app-debug.apk`
- APK SHA-256: `03749779D6A21DBB29626CF69F33203C231860EF0DE7D9B642A2AADD3C248670`.

# 2026-11-30 generation-queue numeric validation APK

- `GenerationQueue.validateInputFiles` now rejects invalid dimensions/Steps/CFG, denoise strength, ControlNet/IP-Adapter strengths, LoRA weights, and mismatched LoRA arrays before JNI.
- Added regression coverage for a non-finite restored IP-Adapter strength.
- Full `:app:testDebugUnitTest` passed: 80 tests, 0 failures, 0 errors.
- GitHub Actions `46375175765` passed Java/resources/C++/JNI compilation, Lint, ARM64/Vulkan checks, and APK packaging.
- APK: `.ci-artifacts-46375175765-apk/app-debug.apk`
- APK SHA-256: `060DB48EFFFB022D8642F8F2BA678C3DD0F9EFE6B1CF1932BD13EDBB454FBFA5`.

# 2026-11-30 IP-Adapter non-finite strength guard

- `DglIpAdapterGraph.build(...)` now rejects `NaN` and infinite single-reference strengths before a DGL request is emitted.
- Added `DglIpAdapterGraphTest.rejectsNonFiniteSingleReferenceStrength`.
- Targeted graph tests and the full `:app:testDebugUnitTest` suite passed: 80 tests, 0 failures, 0 errors.
- GitHub Actions `46373627328` passed Java/resources/C++/JNI compilation, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `A40F9A392F384FA9FFED4744A7177B58C6111FE1E2D6B4497CBE94DA56F2FAA0`.

# 2026-11-30 current workspace regression verification

- Command: `gradlew.bat :app:testDebugUnitTest --no-daemon --max-workers=1`.
- Result: `BUILD SUCCESSFUL`; 80 tests passed, 0 failures, 0 errors.
- This is a JVM/unit-test verification only. It does not promote real IP-Adapter, ControlNet, Depth/OpenPose, or physical-device Vulkan inference to verified status.

## 2026-11-30 IP-Adapter ControlNet sampler fix verification

- Actions [46371744376](https://github.com/deca19/LocalCanvas/actions/runs/46371744376): PASS.
- Source head: `aa2d9a100fc1aa7b006d653e94c63a29a0a55fd8`.
- APK SHA-256: `B25CE9B1DB7328D10812805B3DC5302901FF5F7902F5CD5E564E59E49B5BB66B`.
- ARM64 APK contains the native engine, ONNX Runtime, and TensorFlow Lite libraries.

## 2026-11-30 DGL CPU RNG execution verification

- Actions [46370246110](https://github.com/deca19/LocalCanvas/actions/runs/46370246110): PASS.
- The smoke test executed a CPU-seeded `tensor::randn_like` graph and checked output type, byte size, and finite values.
- Log result: `DGL host tensor smoke PASS`.

## 2026-11-30 portable DGL RNG APK verification

- Actions [46368927844](https://github.com/deca19/LocalCanvas/actions/runs/46368927844): PASS.
- Source head: `e764b84d29c0e766fb8cc93a7af3df52be1c2860`.
- ARM64 APK SHA-256: `810E63B8353A5C3337527A24907D705349508728EEA79D528FB5F1FB5727434C`.
- APK inspection found `liblocalcanvas_native.so`, `libonnxruntime.so`, `libonnxruntime4j_jni.so`, and `libtensorflowlite_jni.so` under `lib/arm64-v8a/`.

## 2026-11-30 DGL host smoke verification

- Actions [46368190849](https://github.com/deca19/LocalCanvas/actions/runs/46368190849): PASS.
- Ubuntu CPU host built stable-diffusion.cpp `dee497f` and ran `sd_dgl_check` plus two `sd_dgl_run` tensor passes.
- Log result: `DGL host tensor smoke PASS`.
- This is an API/tensor smoke test without diffusion model weights; it does not prove IP-Adapter or ControlNet image generation.

## 2026-11-30 corrected remote APK checkpoint

- The first character-sheet remote attempt failed because a non-ASCII Java blob was transferred with corrupted text encoding. The source blob was replaced with raw UTF-8 bytes before rerunning CI.
- Corrected source head: `a79fcea40745ad71e07ce43ba6c8e0647cdc2ea0`.
- Actions: [46366612514](https://github.com/deca19/LocalCanvas/actions/runs/46366612514) — success.
- ARM64 APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `820C274719138BADC8EE84711A41FF226452238524507289B9177B261E116EB6`.
- APK contains `lib/arm64-v8a/liblocalcanvas_native.so`, ONNX Runtime, and TensorFlow Lite ARM64 libraries. This proves packaging and CI checks only; physical-device inference remains unverified.

## 2026-11-30 character sheet queue checkpoint

- Added `CharacterSheetPlan` and a Character Studio `시트 생성` action for four independent queued views.
- Command: `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`.
- Result: 80 tests passed, 0 failures/errors; Java compilation, Lint, ARM64 native build, and APK packaging passed.
- Local APK SHA-256: `DB35382D4CC7432FCD32CA7489241DF3F0D5360C2C51ECC506560A292D90F623`.
- Remote Actions run `46365928609` is queued for this source checkpoint.

## 2026-11-30 LoRA JNI boundary validation

- Native generation now rejects missing paired LoRA arrays, mismatched path/weight counts, non-finite weights, and weights outside `-2..2` instead of silently truncating or forwarding invalid values.
- `:app:testDebugUnitTest`: PASS, 77 tests, 0 failures.
- ARM64 CMake/native build and `:app:assembleDebug`: PASS.
- APK SHA-256: `2E91C239E2813A3ABB763A5767952811826502672B4A7EB35E3A287C5181A983`.

## 2026-11-30 Remote CI runner stall

- Latest APK run `46360892711` and DGL run `46360559736` were observed in progress for an extended period without advancing past Android SDK installation and DGL CMake build, respectively.
- Cancellation requests were submitted to avoid duplicate runner load; no remote APK success or DGL success is claimed from these runs.
- The workflow now bounds engine fetch, SDK-manager discovery, DGL configure/build/smoke execution, and job duration. Local verification remains authoritative for the code change.

## 2026-11-30 Depth ControlNet catalog refresh

- Verified the Depth ControlNet URL with HTTP HEAD: `200 OK`.
- Verified expected size: `722,598,642` bytes.
- Verified catalog hash: `dc7050b6b43d09158d076a3fefd0c8334aa94dabec009260850ad0bda31bdd69`.
- `:app:testDebugUnitTest`: PASS after adding the catalog regression assertion.
- This verifies catalog/download metadata only; it does not claim Depth preprocessing or runtime image generation.

## 2026-11-30 Depth ONNX preprocessing refresh

- Added `com.microsoft.onnxruntime:onnxruntime-android:1.20.0`.
- `:app:testDebugUnitTest`: PASS, 75 tests, 0 failures, 0 errors.
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS with ARM64 native build and ONNX Runtime libraries.
- APK contains `lib/arm64-v8a/liblocalcanvas_native.so`, `libonnxruntime.so`, and `libonnxruntime4j_jni.so`.
- APK SHA-256: `D0FF53FDE62333BF90AB8DB17279CA5ED0C462F1662D42EFB30BCAD9B587AECA`.

## 2026-11-30 OpenPose TFLite preprocessing refresh

- `:app:testDebugUnitTest`: PASS, 77 tests, 0 failures, 0 errors, after adding TFLite validation and OpenPose catalog/dependency coverage.
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS with ARM64 CMake/native build.
- APK contains `lib/arm64-v8a/liblocalcanvas_native.so`, `libonnxruntime.so`, `libonnxruntime4j_jni.so`, and `libtensorflowlite_jni.so`.
- APK SHA-256: `82D5AA62CD2EC39E6B8A9CFD818ECDC3C8CFC3DAB4943372085E5CD943EBDCCC`.
- The OpenPose implementation is limited to a single 18-keypoint body skeleton and has not been run on a physical Android device.
- MiDaS model catalog metadata is verified; Android/Adreno runtime execution remains unverified by request.

## 2026-11-30 model catalog verification refresh

- Six catalog URLs returned HTTP `200 OK` through HEAD requests.
- `:app:testDebugUnitTest`: PASS, 69 tests, 0 failures, 0 errors.
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS, ARM64 CMake/native build included.
- APK SHA-256: `5F131727A67E0BA042BC7251DBC8CC3B7D9F029D508ACC7B1FB09D1818D33BCA`.
- The test confirms verified catalog sizes and hashes; it does not download multi-gigabyte model files.
- Actions run `46323329604`: cancelled after a stale SDK-installation runner; no CI artifact was used as evidence.

## 2026-11-30 Direct Conv verification refresh

- `:app:testDebugUnitTest`: PASS, 68 tests, 0 failures, 0 errors.
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS, ARM64 CMake/native build included.
- JNI wrapper compile regression after adding Direct Conv: fixed and reverified.
- APK SHA-256: `42D1276E30A739F136F3FB825C8E14D2EE61F3173532CBBE32165BD042B4B51F`.

## 2026-11-30 latest local verification

- Source commit: `c7e0f118f1954d30e3e253cb160350121432ee57`.
- `:app:testDebugUnitTest`: PASS, 68 tests, 0 failures, 0 errors.
- `:app:lintDebug`: PASS.
- `:app:assembleDebug`: PASS, including ARM64 CMake/native build.
- APK SHA-256: `CE3F7D8B9A86284CB38640982ED03C4C2008517C15BA44F83943847AC51E72C6`.
- LoRA dataset image plus same-basename UTF-8 `.txt` sidecar caption pairing: Java-compiled and packaged; no physical document-provider test was claimed.
- GitHub Actions run `46320472374` for remote commit `854737bb3ca29ba31a26d2c0b2dd55933a860a35`: still `in_progress` at report time.
- Real model inference, physical Vulkan/CPU fallback, thermal, battery, and Adreno checks remain excluded.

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

## 2026-11-29 verification refresh

- `./gradlew.bat --max-workers=2 :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`: PASS
- Java/resource compilation: PASS
- ARM64 CMake native build and APK packaging: PASS
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK SHA-256: `3CF87C99614598E3F782CD6375A477AB2E2D7A40D6B0C6DF57C768E63EBF6129`
- Webtoon JPEG segmented export: Java compile and APK build verified; device rendering not claimed.
- `ModelManagerHttpIntegrationTest` isolated run: PASS
- Full unit-test count after coordinate/download changes: 31 passed, 0 failed
- Last-Modified resume validation: Java compilation and unit-test suite PASS
- `MaskCoordinateTransformTest`: 2 passed
- MaskCanvasView zoom/pan and webtoon image-import code: Java compilation, Lint, and APK packaging PASS
- Webtoon PNG/JPEG export progress and cancellation wiring: Java compilation, Lint, and APK packaging PASS
- LoRA training project tests: 2 passed; total unit tests: 33 passed, 0 failed
- LoRA project UI/data validation and JSON save/restore: Java compilation, Lint, and APK packaging PASS
- Multiple LoRA dataset image import and project-private copy: Java compilation, Lint, and APK packaging PASS
- Prompt randomizer, prompt mixing, and approximate token display: Java compilation, Lint, and APK packaging PASS
- Character action/target/region profile persistence: Java compilation, Lint, and APK packaging PASS
- Director CPU sketch/color-grade preview and gallery two-image comparison: Java compilation, Lint, and APK packaging PASS
- Physical-device Vulkan, CPU fallback, thermal/battery, Adreno compatibility, speed and image-quality checks: intentionally not run per request

## Latest incremental verification

- `GenerationComparisonPlanTest`: validates Steps/CFG list parsing, broadcast behavior, seed preservation, and range rejection.
- `ControlNetBindingSetTest`: validates multi-entry JSON round-trip and rejects ambiguous multi-entry selection for the current single-input native ABI.
- `ReferenceConfigTest`: validates multi-role reference preset persistence and range checks.
- `GenerationComparisonPlanTest`: validates Cartesian Steps × CFG × Seed expansion and the 32-job safety limit.
- `DglIpAdapterGraphTest`: validates host-input graph escaping plus sampler/scheduler propagation.
- Director CPU outputs are saved as PNG with explicit `ai=false` metadata; no AI result is claimed for these filters.
- Latest XML reports: 41 tests, 0 failures, 0 errors.
- DGL host execution attempt: blocked during Windows host linker setup; exact error and reproduction command are recorded in `DGL_HOST_VERIFICATION.md`. No `sd_dgl_run` success is claimed.
- Added `.github/workflows/dgl-host.yml` and `tools/dgl_host_smoke.cpp` for a CPU CI verification of valid/invalid graph checks, external F32 tensor input, output values, context reuse, cancellation, and release. CI execution is pending remote branch synchronization.
- Prompt token estimate updates while editing; comparison jobs use the existing generation queue.
- Command: `./gradlew.bat --max-workers=2 :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
- Result: `BUILD SUCCESSFUL`; unit tests, lint, Java compilation, ARM64 CMake/native build, and debug APK packaging passed.

## Latest incremental verification (2026-11-29)

- `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2`: PASS.
- Unit test count: 41 passing, 0 failures.
- ARM64 native CMake build and APK packaging: PASS.
- Local APK SHA-256: `ACE2B7E3A929A3FBB0A427C4B3A53E911C799EF7F4D11EB7894D897E667C5631`.
- Source checkpoint: `91a88a9d0b24146a37d5146f864124863450b692`.
- IP-Adapter + ControlNet graph source assertions: PASS. Actual model inference remains unverified without compatible installed model files/runtime.
- Physical device Vulkan, CPU fallback, thermal, battery, and Adreno checks: intentionally excluded.

## CI final verification (2026-11-29)

- Actions run `46251795515`: PASS.
- Previous CI `testDebugUnitTest`: 42 tests, 0 failures, 0 errors. Current local suite: 43 tests, 0 failures, 0 errors.
- CI Java/resources/C++/JNI compilation, Lint, ARM64 native build, APK packaging: PASS.
- CI APK archive contains `lib/arm64-v8a/liblocalcanvas_native.so` and `lib/arm64-v8a/libomp.so`.
- Vulkan backend compile/link evidence is present in the CI build log; physical Vulkan execution remains intentionally excluded.
- CI APK SHA-256: `8525666DF3CA1F40B4085D3FBB551C09371A4A77E4F7640FB578E2B3C1828EC1`.

## Latest local verification

- Command: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2`
- Result: SUCCESS.
- Native: ARM64 CMake build succeeded; APK packaging succeeded.
- Added test: `DglIpAdapterGraphTest.multiReferenceGraphUsesIndependentNamedInputs`.
- APK SHA-256: `C67813792E5E25AF6E1E447EA2196A2CF1ABF3FD6E2C056991E49B496245A521`.
- Not performed: physical-device inference and Vulkan/CPU fallback runtime validation.

## Final-head CI

- Actions run `46254353135`: SUCCESS.
- CI completed compilation, 43-test suite execution, Lint, ARM64 ELF/JNI/Vulkan checks, and APK packaging.
- CI APK SHA-256: `df4b87836e15946e3c2d597da9899a0ed9102ba06af8242a2d3532c9d1b5caae`.

## Latest local incremental verification

- `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2`: SUCCESS.
- Test suite now contains 45 tests, including independent multi-ControlNet graph coverage.
- ARM64 native CMake build and APK packaging: SUCCESS.

Latest multi-ControlNet CI run `46256378458` also passed compilation, unit tests, Lint, ARM64/JNI/Vulkan checks, and APK packaging. APK SHA-256: `a441193c6cbf536c871bbd7f84e7413e0ee0d025d16a1da6ed0aa2af212f29e1`.

Latest local incremental build after queue wiring: `:app:testDebugUnitTest :app:assembleDebug` SUCCESS; 45 tests and ARM64 native packaging.

Final queue-wiring CI `46273290480` passed all configured checks. APK SHA-256: `1816d889b6dc74c340976048ffae1051dbd371bc944b592893459d7653cba03d`.

## 2026-11-30 local release checkpoint

- Command: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: SUCCESS; 63 tests, 0 failures, 0 errors.
- Native/package checks: ARM64 CMake build and APK packaging passed. AAPT reports versionCode 161 and target SDK 35. `liblocalcanvas_native.so` is AArch64 and declares `libvulkan.so`.
- JNI symbols checked: `nativeGenerateEx`, `nativeUpscale`, and `nativePreprocessCanny`.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK SHA-256: `BB2CDF193A82324A9AA522351E91ED5190788489DDE4ED99F759822EB26D2B63`
- Release: `https://github.com/deca19/LocalCanvas/releases/tag/v19.0-local-20261130`
- APK: `https://github.com/deca19/LocalCanvas/releases/download/v19.0-local-20261130/app-debug.apk`
- Source ZIP SHA-256: `6DF5B84C4BEFF73BA03645E777048DD1565DFF7178AA50A02DF3122664E3A7BA`
- GitHub Actions: the latest external runner remained stuck in the build step and was cancelled; no successful CI artifact is claimed for this checkpoint.
- Not tested by design: physical-device Vulkan/CPU-fallback runtime, Adreno 840 compatibility, thermal/battery behavior, and real-model inference quality.

## 2026-11-30 pre-generation model integrity checks

- Command: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `BUILD SUCCESSFUL`; 73 tests, 0 failures, 0 errors; Lint passed; ARM64 CMake/native build and APK packaging passed.
- New code path: model integrity inspection is performed off the UI thread before queue submission.
- APK SHA-256: `F40B900DCB492FCA89CC50A22B80A18E42E34FAF6DA043E27A2AF650CE7CF589`.
- GitHub Actions `46352773162`: cancelled while restoring the SDK cache; no CI APK or CI SHA is claimed.

## 2026-11-30 GitHub Actions verification — 46353386562

- Result: SUCCESS; unique 73-test JVM suite passed in Debug and Release variants with 0 failures, 0 errors, and 0 skipped.
- Lint, Java/resources, ARM64 native CMake/JNI build, Vulkan linkage, APK integrity, and artifact upload passed.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15347313715`).
- CI APK SHA-256: `FC8099EDA95B6DB85C2DD5614B9ED4F3DC16E26BCBC467BAEF7F23E22BC4DC6F`.
- Run: https://github.com/deca19/LocalCanvas/actions/runs/46353386562

## 2026-11-30 queue input validation

- Command: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `BUILD SUCCESSFUL`; 73 tests, 0 failures, 0 errors; Lint passed; ARM64 CMake/native build and APK packaging passed.
- New coverage: stale Img2Img/Inpaint input rejection and mismatched multi-ControlNet array rejection before JNI.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK SHA-256: `8B39A9351DD14359D1B48CB402A8947078775AE9226CC81D8D8AADA690ACAAF1`
- Not tested by design: physical-device Vulkan/CPU-fallback runtime, Adreno 840 compatibility, thermal/battery behavior, and real-model inference quality.

## Prompt preset management increment

- Added confirmed preset deletion in Prompt Studio; prompt history and the offline tag catalog remain untouched.
- Command: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: SUCCESS; 63 tests, 0 failures, 0 errors; ARM64 native build and APK packaging passed.
- APK SHA-256: `766E01E2848796BB99AE904251CCAE210C622C35563520E824AFB8B834958812`
- Release: `https://github.com/deca19/LocalCanvas/releases/tag/v19.0-local-20261130-preset`
- Source ZIP: `https://github.com/deca19/LocalCanvas/releases/download/v19.0-local-20261130-preset/LocalCanvas-v19.0-local-20261130-preset-source-2.zip`
- Source ZIP SHA-256: `6D7384E55BE2F0961B479B10BADD8E43718639155F0A06C678F5E3949CD15D8B`

## Gallery restore input preservation increment

- Queue jobs retain original IP-Adapter and ControlNet source paths in addition to temporary inference files.
- Gallery metadata and settings restore now use those source paths when they remain available; missing files are not fabricated.
- Command: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: SUCCESS; 63 tests, 0 failures, 0 errors; ARM64 native build and APK packaging passed.
- APK SHA-256: `56941D49B420C95DF50E8244CEAC2440F2456322043ACB18D1FD5A2766ECB161`

## Model duplicate protection increment

- Model import rejects exact duplicate files using size plus SHA-256 before atomic replacement; different content remains importable.
- Command: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: SUCCESS; 64 tests, 0 failures, 0 errors; ARM64 native build and APK packaging passed.
- APK SHA-256: `F41B5453D5A4D015AD13EDEB21DDC5E7C683C6693A5A2111EA19B40248351E34`
# 2026-11-30 — LoRA import safety checkpoint

- Command: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `BUILD SUCCESSFUL`; 65 unit-test cases; lint passed; ARM64 CMake/native build and APK packaging passed.
- New coverage: same-size same-content LoRA duplicate detection by SHA-256.
- LoRA import now validates format, acquires a write lease, rejects queued-use replacement, rejects exact duplicates, and atomically activates the file.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `8F30A6126C2BEE630E90CA90632F2B51825A4C0965DD649BC507437DD82CC7F5`
- Physical-device Vulkan, CPU fallback runtime, and model inference remain intentionally unverified.

# 2026-11-30 — LoRA sidecar caption checkpoint

- Added and tested UTF-8 adjacent `.txt` caption import with explicit overwrite behavior.
- Command: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `BUILD SUCCESSFUL`; 66 unit-test cases; lint passed; ARM64 CMake/native build and APK packaging passed.
- APK SHA-256: `29E2E876689C288C146FFCC82806CF784793A2EA0E2214F142A57DCDAF9FE69A`.
- AI auto-captioning and native LoRA training remain unimplemented and are not implied by this feature.

# 2026-11-30 ControlNet catalog verification

- Command: `gradlew.bat :app:testDebugUnitTest --tests com.localcanvas.app.ModelStatusTest --no-daemon --max-workers=1`
- Result: PASS.
- Full command: `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: PASS; 70 tests, 0 failures, 0 errors; Lint PASS; ARM64 native CMake build and APK packaging PASS.
- Added regression coverage for five verified SD1.5 ControlNet catalog entries and their sizes/hashes.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `C95A3A924B71691D683363991857A96E018028130CA4386C0E62F1B878676DF6`
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, and Adreno runtime validation.
# 2026-11-30 ControlNet selector verification

- Command: `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: PASS; 71 tests, 0 failures, 0 errors; Lint PASS; ARM64 native CMake build and APK packaging PASS.
- Added selector regression tests proving that Canny is not substituted for Lineart and an exact Lineart model is preferred.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `6498C52798CEBB9BEFAEF9FE0CFE3234DBDDB129E15636730F2B38F415CE0F5F`
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, and Adreno runtime validation.
# 2026-11-30 GitHub Actions verification

- Run: [46327975852](https://github.com/deca19/LocalCanvas/actions/runs/46327975852)
- Head: `45014a8f0ecba25c52a78058844d8112beb6e430`
- Result: SUCCESS.
- Verified: Java/resources, C++/JNI, unit tests, Lint, ARM64 ELF, Vulkan linkage, APK packaging, and artifact upload.
- Artifact: `localcanvas-v16.1-native-arm64-debug`
- APK SHA-256: `C00B4402EEA515896D5F227740127D5ADF4DFD6ABF1243A49117E29C4E2021C8`
## 2026-11-30 current combined-conditioning checkpoint

- Added and source-tested the IP-Adapter + multi-ControlNet DGL route with independently named reference and control image tensors.
- Added JNI boundary validation for 1–16 reference images and 2–8 ControlNet images.
- Local command: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`.
- Result: 78 tests passed, 0 failures; Lint passed; ARM64 CMake/native build and APK packaging passed.
- Local APK SHA-256: `96459F884FF808AAF9EB2F13FE6EF5A968EEE87C154B7D4BEAF296BFB1B40E27`.
- GitHub Actions manual run `46364261329` completed successfully for remote verification.
- Remote artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15351832049`).
- Remote APK SHA-256: `82645876F0458A3C84F4331EECA87462FCB57CC9AFF3EFD8B1575B680CEF5182`.
- Real-model DGL execution and physical-device inference remain unverified by design.

## 2026-11-30 GitHub Actions regression verification

- Run: [46424700469](https://github.com/deca19/LocalCanvas/actions/runs/46424700469)
- Result: PASS; 204 tests, 0 failures, 0 errors, 0 skipped.
- Lint, ARM64 ELF architecture, JNI symbols (`nativeGenerateEx`, `nativeUpscale`, `nativePreprocessCanny`), Vulkan linkage, APK ZIP integrity, and artifact upload: PASS.
- Native contract change covered: single-reference IP-Adapter with active LoRA routes through `nativeGenerateEx` rather than the DGL-only path.
- Real downloaded-model inference and physical-device runtime: NOT VERIFIED by design.

## 2026-11-30 GitHub Actions regression verification — routing

- Run: [46426876470](https://github.com/deca19/LocalCanvas/actions/runs/46426876470)
- Result: PASS; 206 tests, 0 failures, 0 errors, 0 skipped.
- New regression coverage: single-reference IP-Adapter with active LoRA and ControlNet falls through to the native generation contract instead of the DGL-only rejection branch.
- Lint, ARM64 ELF architecture, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload: PASS.
- Real downloaded-model inference and physical-device runtime: NOT VERIFIED by design.

## 2026-11-30 GitHub Actions verification — model-store hashes

- Run: [46429162181](https://github.com/deca19/LocalCanvas/actions/runs/46429162181)
- Result: PASS; 210 tests, 0 failures, 0 errors, 0 skipped.
- Model-store hash propagation tests, Java compilation, C++/JNI build, Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK integrity, and artifact upload: PASS.
- Real downloaded-model inference and physical-device runtime: NOT VERIFIED by design.

## 2026-11-30 GitHub Actions verification — JNI error cleanup

- Run: [46431332883](https://github.com/deca19/LocalCanvas/actions/runs/46431332883)
- Result: PASS; 210 tests, 0 failures, 0 errors, 0 skipped.
- C++ null-context callback guard, Java compilation, C++/JNI build, Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK integrity, and artifact upload: PASS.
- Real downloaded-model inference and physical-device runtime: NOT VERIFIED by design.

## 2026-11-30 GitHub Actions verification — download coordination

- Run: [46433588940](https://github.com/deca19/LocalCanvas/actions/runs/46433588940)
- Result: PASS; 210 tests, 0 failures, 0 errors, 0 skipped.
- Atomic download reservation, Java compilation, C++/JNI build, Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK integrity, and artifact upload: PASS.
- Real downloaded-model inference and physical-device runtime: NOT VERIFIED by design.

