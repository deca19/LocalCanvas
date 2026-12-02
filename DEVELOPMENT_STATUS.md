# LocalCanvas V19.0 Development Status

## 2026-12-03 — CI hosted-runner timeout safeguards

- Added step-level timeouts to Android tool setup and stable-diffusion.cpp cache restoration.
- Three post-change hosted runs stopped updating during setup/compile and were cancelled; none is counted as a successful CI build for the latest workflow commit.
- The previously successful ARM64/JNI/Vulkan/APK Actions run remains the authoritative CI baseline.

## 2026-12-03 — Backup checksum verification

- Project/settings backups now write an atomic SHA-256 sidecar and verify it before restoring; tampered backups are skipped.
- Local verification: unit tests, Lint, ARM64 native CMake, and APK packaging passed; local APK SHA-256 `1BB8606C8A899BC66F996F9C04E5E3CD55142A7EF600C018DF71BA0985C0E23A`.
- GitHub Actions reruns were interrupted by a stale hosted-runner setup/cache state; the prior successful CI build remains the authoritative engine/APK verification baseline.

## 2026-12-03 — Persistent diagnostic report storage

- Sanitized diagnostic reports are now written under the app's persistent private `files/diagnostics/` directory before sharing through `FileProvider`.
- Local verification: `:app:testDebugUnitTest`, Lint, ARM64 native CMake, and APK packaging passed; local APK SHA-256 `B9BE89C02B743D7C4E944ADFE198D711DA344E7C459238D291BA529DEE23B8A6`.
- Actions [46928554949](https://github.com/deca19/LocalCanvas/actions/runs/46928554949) passed on `1ee2df7d967a26fc04ea85cdf7fda4376aacb309`; CI APK artifact ID `15633621320`; official CI SHA-256 `f11603f4b8e2f27992b8367f093b90eeda4ba65292db0a9c697ac3ca036cb16a`.

## 2026-12-03 — Atomic Gallery MediaStore export

- Gallery exports now use Android `IS_PENDING`, publish only after the image stream closes successfully, and delete the MediaStore row on failure.
- Empty or missing source files are rejected before export.
- Local verification: 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Actions [46926472358](https://github.com/deca19/LocalCanvas/actions/runs/46926472358) passed on `2485d1f3954464fc5f113d8d818b9142c16cff5d`: 214 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15630284958`; official report SHA-256: `44dba0106e2eb7e0cc8c935b648c4d50c4e2260b3d423c8ab70dd3d010704be3`.

## 2026-12-03 — File-based diagnostic report sharing

- Diagnostic export now shares the saved sanitized `.txt` report as an Android `FileProvider` attachment instead of only copying its text into the share intent.
- Local verification: Java, 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Actions [46923972444](https://github.com/deca19/LocalCanvas/actions/runs/46923972444) passed on `77910a9b577f20b004295e689b32b716a0a80c65`: 214 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15630207738`; official report SHA-256: `5f7f7f47efdd90a1c0e9376af7dc41066a8aa69c8e32e0cfe4b538d09b594d6e`.

## 2026-12-03 — One-tap dependency installation and integrity revalidation

- Model-store installation now downloads missing IP-Adapter, Depth, and OpenPose auxiliary assets before the selected parent model.
- Existing dependencies are revalidated for supported format and SHA-256 before reuse; invalid files are eligible for replacement.
- The installation plan is covered by a regression test and preserves resumable download/cancel behavior.
- Local verification: 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Actions [46921300622](https://github.com/deca19/LocalCanvas/actions/runs/46921300622) passed on `6fc594bd7be004157c1e642a9034ea3d9214f180`: 214 tests, ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15631155120`; official report SHA-256: `d91eed83f3504e5f0b1b571246ebcddc563bc4fe0189491484640429cc0a52ca`.

## 2026-12-03 — JNI conditioning range validation

- JNI now rejects non-finite or out-of-range single ControlNet, IP-Adapter, and Img2Img strengths before calling the native engine.
- This protects restored queue jobs from bypassing the UI range checks.
- Local verification: 106 unit tests, Lint, Java, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `4DF9772F4281EAA96A7CF3CA85527BE9BEF1836C4F5B09BA49F8864D134B8814`.
- Actions [46915179889](https://github.com/deca19/LocalCanvas/actions/runs/46915179889) passed on `0c88552bee52e5f5dded13b998bca0f4ec4ce01b`: 212 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15624723478`; official report SHA-256: `b2ff0884eca25868590f1b2a5615129f71000ac87062f43db5832ca5b9f190cc`.

## 2026-12-03 — Preserve multi-ControlNet strengths

- Fixed a real queue-construction bug where every multi-ControlNet binding was replaced with `0.8`, ignoring the user's per-input strength.
- The configured values are now clamped and preserved through the queue, DGL/native dispatch, persistence, and gallery metadata.
- Regression coverage now round-trips LoRA weights, multi-ControlNet strengths, and multi-reference IP-Adapter strengths.
- Local verification: 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `F63712BF0DBB7761233D64A4DBEC6BA34912C2DE53A4190FAF0D80833D32685D`.
- Actions [46912774000](https://github.com/deca19/LocalCanvas/actions/runs/46912774000) passed on `ffe69f653960f81bdbe5209374f5488a1816a59a`: 212 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15624901633`; SHA-256: `45D1C9BE54D41EF5E8B9FB1715F9F63CB39CBF9BD7FB3DB2A9C8257B8A01DFBB`.

## 2026-12-03 — Installed model favorite filter

- The local model-store screen now filters installed assets by the persisted stable-ID favorite state.
- The filter is limited to the local model tab and does not affect online search, LoRA management, activation, or deletion.
- Local verification: 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `7975DBE1D9AF7A438966CC78D9DBD12F7882A44691CE4A18658AC3E826074866`.
- Actions [46910426056](https://github.com/deca19/LocalCanvas/actions/runs/46910426056) passed on `6c180692ab773789290da26f5579cbe9e8977caf`: 212 tests and ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15623050667`; SHA-256: `645BB5606113FAB5E8B269166F86D57C662062D5DEF918E323EEB8BD77AF6625`.

## 2026-12-03 — Installed asset favorites

- Installed checkpoint, VAE, ControlNet, IP-Adapter, image-encoder, preprocessor, and upscaler entries now have persistent favorite toggles keyed by stable asset ID.
- Favorite state is independent of ON/OFF activation and deletion, so favoriting never changes model files.
- Local verification: Java, 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `9510F98786E067D09AA6F3132D81A4ABD0C6E1E7B7CE3E8F3AF98915185C8836`.
- Actions [46907634881](https://github.com/deca19/LocalCanvas/actions/runs/46907634881) passed on `e9f77ccadd70d7a0e51ada8f7b38d7f75e5de365`: 212 tests, Lint, ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15620020903`; SHA-256: `D5956C773B184EAC0506369D7A51BA8C411BE094B4FD390CB604708908BC7CE4`.

## 2026-12-02 — Persistent model-store favorites

- Online checkpoint and LoRA results now have a persisted favorite toggle in app preferences.
- Favorite state is keyed by source, result ID, and exact download URL, so files are not modified or duplicated.
- Local verification: 106 tests, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `78B2CD7172189C0B0AD1005DF40515B7559781E6A9BCF61B394A754C98F5C5E5`.
- Actions [46904081869](https://github.com/deca19/LocalCanvas/actions/runs/46904081869) passed after a controlled rerun: 212 tests, 0 failures/errors/skips, Lint, ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15619111846`; SHA-256: `70d141b919a6ce05f9cc8af85266cc2941f6c432747e62bb5ad91bc7dad370a`.

## 2026-12-02 — Model-store file selection and display

- Online model results now expose version, exact file name, and reported file size before download.
- Search results reject non-model assets by kind: previews, archives, config files, and incompatible extensions are not offered as one-tap installs.
- Local verification: 106 unit tests, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `6AAB419DF904100D1D596045C889734CD5091C7AA372759E8334F64CF1F57CAB`.
- Actions [46901434140](https://github.com/deca19/LocalCanvas/actions/runs/46901434140) passed: 212 tests, 0 failures/errors/skips, Lint, ARM64/JNI/Vulkan/APK checks.
- CI APK artifact ID: `15617825083`; SHA-256: `b1b5f80838b31936244f599b7fbb0cc46693629221e4a2c5153fb340fb082508`.

## 2026-11-30 — Actions 46435897631 integrity-status APK

- GitHub Actions [46435897631](https://github.com/deca19/LocalCanvas/actions/runs/46435897631) passed on source `4dc14b13ae1b10213f60b2a116a56c8286065612`.
- Java/resources, unit tests, Lint, ARM64 native build, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload passed.
- APK artifact ID: `15388930404`; CI APK SHA-256: `e8fa9226fac1dc6d3a5b43a3d7f7aecace092c0e2f632615beb55bcf785ce02d`.
- This verifies build and packaging contracts only; real model inference and physical-device Vulkan/CPU fallback remain unverified.

## 2026-11-30 — Local verification after remote integrity-status change

- Current local source `e7c4a73` passed `:app:testDebugUnitTest`, `:app:lintDebug`, and `:app:assembleDebug` with one worker and the existing Gradle cache.
- Unit-test result: 105 tests, 0 failures, 0 errors, 0 skipped.
- ARM64 native CMake and APK packaging passed. Local APK SHA-256: `962F20D4CA0B58919A6F92760B8B46FD2FDDD1A6413FECE05DFDE5CE238C4D63`.
- This local build does not verify real model inference or physical-device Vulkan/CPU fallback.

## 2026-11-30 — LoRA architecture selection

- LoRA 제작 프로젝트 화면 now stores the user-selected base architecture instead of silently retaining the SD 1.5 default.
- The architecture is carried into project JSON, external trainer config, and ZIP package metadata.
- This remains dataset/configuration preparation; Android-side LoRA training is not claimed.

## 2026-11-30 — Actions 46409972995 LoRA integrity APK

- GitHub Actions `46409972995` passed Java/resources/C++/JNI, unit tests, Lint, ARM64 ELF, JNI symbol, Vulkan linkage, APK integrity, and artifact upload checks.
- Remote source: `5bfec1c9f4a37b5def7174e320c8479129a56b8d`.
- Remote APK SHA-256: `f4181e7374afe2c90` (full value is recorded in the Actions `apk-sha256.txt` artifact).
- The next source checkpoint adds standalone manifest SHA-256 fields and updates this report locally.

## 2026-11-30 — LoRA manifest integrity update

- Standalone and ZIP LoRA manifests now include per-image SHA-256 values.
- Local incremental `lintDebug` and `assembleDebug` passed with ARM64 CMake native build.
- Local APK SHA-256: `462A02FDDCC8BE4243C94185715605445C218E2BC56B3482B534F450A55F86FB`.

## 2026-11-30 — External LoRA trainer preflight

- `LoraTrainingProject` now exports validated `trainer_config.json` and includes it in self-contained dataset ZIPs.
- The config explicitly identifies external training requirements and prevents the UI or reports from implying that Android performed LoRA optimization.
- Targeted unit test, lint, Java compilation, ARM64 CMake build, and debug APK packaging passed locally.
- Local APK SHA-256: `0075624C97177891337BAFF8DA9D77985F56500EE3BABB44B7D6CEC22391C867`.

## 2026-11-30 대기열 UI metadata checkpoint

- 대기열 화면에 각 작업의 예약 시각과 낮음·보통·높음 우선순위를 표시한다.
- GitHub Actions [46406278024](https://github.com/deca19/LocalCanvas/actions/runs/46406278024) passed Java/resources/C++/JNI compilation, tests, Lint, ARM64/Vulkan checks, and APK packaging.
- CI APK SHA-256: `867335A7D272277E224D8F3125E1ABBDDF1299CE418EB47AA90EE29486CC56AE`; artifact `localcanvas-v16.1-native-arm64-debug`.

## 2026-11-30 생성 우선순위 checkpoint

- 생성 화면에 낮음·보통·높음 우선순위 설정을 추가했다.
- 예약 시각에 도달한 작업 중 우선순위가 높은 작업을 먼저 처리하며, 우선순위는 대기열 JSON에 저장·복원된다.
- 우선순위 범위(-1~1) 보정과 JSON round-trip 회귀 테스트, Lint, ARM64 native build, APK packaging이 로컬에서 성공했다.
- GitHub Actions [46404237314](https://github.com/deca19/LocalCanvas/actions/runs/46404237314) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- CI APK SHA-256: `C96FE48DEF95468C3FB36C42126027C966108B95C4A9C5BCB1C4B1FCF7C3A7E0`; artifact `localcanvas-v16.1-native-arm64-debug`.

## 2026-11-30 생성 예약 대기열 checkpoint

- 생성 화면에 지연 시간(분) 기반 예약 설정을 추가했다.
- `GenerationQueue.Job.scheduledAt`을 JSON에 저장·복원하고, 예약 시각 전에는 작업을 시작하지 않는다.
- 예약 작업이 앞에 있어도 실행 가능한 즉시 작업을 막지 않도록 due 작업을 선택한다.
- `GenerationQueueTest`의 예약 시각 round-trip 검증, Lint, ARM64 native build, APK packaging이 로컬에서 성공했다.
- GitHub Actions [46402262025](https://github.com/deca19/LocalCanvas/actions/runs/46402262025) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- CI APK SHA-256: `27F599C60A272D84F8FEF5A80C85AA64D288671F1D1B5C98216FDF265681BB3B`; artifact `localcanvas-v16.1-native-arm64-debug`.
- 예약은 앱 내부 대기열 기능이며 OS 알람이나 기기 절전 중의 실기기 실행은 검증하지 않았다.

## 2026-11-30 GIF animation export checkpoint

- Added a dependency-free GIF89a encoder and a gallery action that exports two or more selected images as a normal frame animation.
- The export is explicitly not AI video generation; it uses selected gallery frames, a fixed 3-3-2 palette, LZW compression, and atomic `.part` output.
- Added JVM regression coverage for GIF89a headers, multiple frame blocks, trailer bytes, and RGB palette quantization.
- Local verification: `:app:testDebugUnitTest --tests com.localcanvas.app.AnimatedGifEncoderTest :app:lintDebug :app:assembleDebug` — PASS.
- Local APK SHA-256: `B0D45AF8A9A62D3442CB7476F176EE34EF8113DB70E6D0D17F8647F9F7F38C82`.
- GitHub Actions [46400057465](https://github.com/deca19/LocalCanvas/actions/runs/46400057465) passed after the remote file mapping and engine-cache fixes. APK SHA-256: `691F56D28AF1BFD2D5D0A6EF4046CD331E1E454DC88CF2102C7CDE683665941B`.
- Artifact: `localcanvas-v16.1-native-arm64-debug`; APK includes `liblocalcanvas_native.so`, `libonnxruntime.so`, and `libtensorflowlite_jni.so` under `lib/arm64-v8a/`.
- AI video, audio, and speech generation remain unimplemented.

## 2026-11-30 ControlNet/IP-Adapter restore-state guard APK

- Source: `f4f6eebdd086b0817bd9258d685234cad7f4d656`.
- Added pre-JNI rejection for orphaned ControlNet metadata and mismatched IP-Adapter reference-image/strength arrays, with regression coverage.
- GitHub Actions [46391772372](https://github.com/deca19/LocalCanvas/actions/runs/46391772372) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `B53D3416E333BBD2F093F1EB9CD4EF27F7DC3D8F0D2774BB13CFF2B18802CA11`.
- The APK contains `liblocalcanvas_native.so`, `libonnxruntime.so`, and `libtensorflowlite_jni.so` for ARM64. This verifies validation and packaging; real model inference remains unverified.

## 2026-11-30 LoRA array-state guard APK

- Source: `3886e4f9eec4220e08568dc75a831c18cf18e5ed`.
- Queue validation now rejects restored jobs where LoRA paths and LoRA weights are present in mismatched null states, preventing malformed metadata from crossing the JNI boundary.
- GitHub Actions [46390112088](https://github.com/deca19/LocalCanvas/actions/runs/46390112088) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `0122EEE9AF50958DFC9055B00F382F2F6A4C1A8A2CCB059BF75D03F503965F63`.
- The APK contains `liblocalcanvas_native.so`, `libonnxruntime.so`, and `libtensorflowlite_jni.so` for ARM64. This verifies malformed-state rejection and packaging; real LoRA inference remains unverified.

## 2026-11-30 LoRA persistence regression test APK

- Source: `082abf48231917e471f0b7b79ae932bc824d6109`.
- Added round-trip coverage for the selected model architecture and each persisted LoRA architecture.
- GitHub Actions [46388007371](https://github.com/deca19/LocalCanvas/actions/runs/46388007371) passed Java/resources/C++/JNI compilation, 20 unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `FFE422EAFDCF8D5D883BD26DE0EF2B7FA48077A8809FCA6863147A51F50AFE38`.
- This verifies restart-safe metadata and packaging only; actual LoRA model inference remains unverified.

## 2026-11-30 LoRA restored-queue compatibility checkpoint

- Source: `9c094d3cd49c8fdc99dd43e186e07f16d9515b58`.
- Queued jobs now persist LoRA architecture metadata. Restored jobs reject a known incompatible LoRA before native submission, while legacy jobs without metadata remain readable.
- GitHub Actions [46385676435](https://github.com/deca19/LocalCanvas/actions/runs/46385676435) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `B3A3CC43DA23C40CAEA3D1EE4625624531C15D2FC453C20D75C940F78CCE7CBB`.
- APK contains `liblocalcanvas_native.so`, `libonnxruntime.so`, and `libtensorflowlite_jni.so` for ARM64. This verifies persistence, compatibility guards, and packaging; real LoRA inference remains unverified.

## 2026-11-30 LoRA pre-JNI structure validation checkpoint

- Source: `0d419ab47dd2630e8ff57adb95ae9d4dc0904041`.
- Active LoRA files are now structurally checked off the UI thread immediately before queue submission; invalid SafeTensors/GGUF files are rejected before JNI.
- Actions [46383644166](https://github.com/deca19/LocalCanvas/actions/runs/46383644166) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `85AD30F7BC5BC656525F4C733DF17F8B2F4D8B9A57AB9DA6DE1D3D138A8D15AC`.
- This verifies file validation and build wiring; actual LoRA model inference remains unverified.

## 2026-11-30 AI upscaler integrity checkpoint

- Source: `e69c54bd4ff890649f88e1ba10175a9936093d54`.
- AI upscaling now validates the selected ESRGAN asset immediately before native execution and rejects invalid output instead of saving a false success result.
- Actions [46381961561](https://github.com/deca19/LocalCanvas/actions/runs/46381961561) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `CDC7AE4FE3D3E64B4E6E7F076A6D39583F754EA505CAFFFD846E1901F45D0B3C`.
- This verifies asset validation and build wiring only; real upscaler model execution remains unverified without a runtime model/device test.

## 2026-11-30 ControlNet vision preprocessor wiring checkpoint

- Source: `48329860d0379629c1e009a7b92b6e6de82b9062`.
- Single and multi-ControlNet Depth/OpenPose preparation now resolves the installed MiDaS/OpenPose model, checks its integrity, and passes the model file to the real ONNX/TFLite preprocessor instead of calling the no-model overload.
- Actions [46380021858](https://github.com/deca19/LocalCanvas/actions/runs/46380021858) passed Java/resources/C++/JNI compilation, unit tests, Lint, ARM64/Vulkan checks, and APK packaging.
- APK SHA-256: `13D002552FECF8BD1111449DB925A92C1C6BC25EE03A3265B3E729DCB3C8571C`.
- This verifies build and wiring only; physical-device inference and real generated-image quality remain outside the requested verification scope.

## 2026-11-30 IP-Adapter ControlNet sampler fix checkpoint

- Source: `aa2d9a100fc1aa7b006d653e94c63a29a0a55fd8`.
- Fixed the single IP-Adapter + ControlNet DGL graph so sampler and scheduler are emitted as validated string literals instead of undefined DGL variables.
- Actions [46371744376](https://github.com/deca19/LocalCanvas/actions/runs/46371744376) passed compilation, unit tests, Lint, ARM64 native build, JNI/Vulkan checks, and APK packaging.
- APK SHA-256: `B25CE9B1DB7328D10812805B3DC5302901FF5F7902F5CD5E564E59E49B5BB66B`.
- Real model execution remains unverified; the fix is source/graph-contract verified.

## 2026-11-30 DGL CPU RNG execution checkpoint

- Actions [46370246110](https://github.com/deca19/LocalCanvas/actions/runs/46370246110) passed on Ubuntu.
- The host smoke test now validates `make_rng("cpu", seed = 7)` and `tensor::randn_like` in addition to valid/invalid graph parsing and tensor arithmetic.
- Log result: `DGL host tensor smoke PASS`.
- This proves the portable RNG/API path; it does not prove diffusion model, IP-Adapter, ControlNet, or physical-device inference.

## 2026-11-30 portable DGL RNG APK checkpoint

- Source: `e764b84d29c0e766fb8cc93a7af3df52be1c2860`.
- Actions [46368927844](https://github.com/deca19/LocalCanvas/actions/runs/46368927844) passed Java/resources, JUnit, Lint, ARM64 native compilation, JNI/Vulkan checks, and APK packaging.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `810E63B8353A5C3337527A24907D705349508728EEA79D528FB5F1FB5727434C`.
- APK contains the ARM64 native engine, ONNX Runtime, and TensorFlow Lite libraries. This remains compile/package verification, not physical-device inference.

## 2026-11-30 DGL host execution and portable RNG checkpoint

- DGL host workflow [46368190849](https://github.com/deca19/LocalCanvas/actions/runs/46368190849) passed on Ubuntu with stable-diffusion.cpp `dee497f`.
- `sd_dgl_check` rejected an invalid graph and accepted a valid graph; `sd_dgl_run` executed the tensor smoke program twice and returned the expected values.
- Android DGL graph builders no longer hard-code the CUDA RNG algorithm. They now use the portable CPU RNG stream, which is valid for Vulkan/CPU Android builds without a CUDA backend.
- This verifies DGL API/tensor execution and graph generation only; it is not a real SD/IP-Adapter/ControlNet model inference result.

## 2026-11-30 corrected remote APK checkpoint

- Corrected remote source head: `a79fcea40745ad71e07ce43ba6c8e0647cdc2ea0`.
- Actions `46366612514` completed successfully after repairing a UTF-8 source transfer issue.
- APK SHA-256: `820C274719138BADC8EE84711A41FF226452238524507289B9177B261E116EB6`.
- Artifact: `localcanvas-v16.1-native-arm64-debug`.
- The build validates Java/resources, ARM64 native packaging, JNI/Vulkan linkage checks, tests, and Lint. It does not prove real-model or physical-device inference.

## 2026-11-30 implementation gap audit

- Added `V19_IMPLEMENTATION_GAPS.md` to distinguish UI/data/JNI scaffolding from actual model execution.
- The audit explicitly keeps mobile LoRA training, AI captioning, dedicated director models, video generation, true regional multi-character generation, real multi-ControlNet execution, and model-specific tokenizer counts out of the completed set.

## 2026-11-30 IP-Adapter + multi-ControlNet composition checkpoint

- Added a combined DGL graph with independently named `image0..image15` reference tensors and `control_image0..control_image7` ControlNet tensors.
- Added JNI `nativeDglRunWithReferencesAndControls` with cardinality and null-input validation.
- GenerationQueue now routes IP-Adapter + multi-ControlNet jobs to this graph when unsupported LoRA/Hires.fix/Img2Img combinations are absent.
- Local verification passed: 78 unit tests, Lint, ARM64 CMake/native build, and APK packaging.
- Latest local APK SHA-256: `96459F884FF808AAF9EB2F13FE6EF5A968EEE87C154B7D4BEAF296BFB1B40E27`.
- Runtime execution with installed real models remains unverified by design.

## 2026-11-30 preprocessor import checkpoint

- Added a dedicated local import action for Depth/Pose preprocessors.
- `.onnx` and `.tflite` source names are preserved during import and then passed through structural validation before atomic activation.
- Local verification passed: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`.
- Latest local APK SHA-256: `1EC5C3ACD574C014CEB2E8894F8A7295FAAD64B227A14987C880535728F5060A`.

## 2026-11-30 current local checkpoint

- Commit: `a026245` (`fix: preserve preprocessor model file formats`).
- Fixed a real installation-path bug: the catalog's OpenPose TFLite asset is now saved as `.tflite` instead of inheriting the ONNX default suffix. MiDaS remains `.onnx`.
- Preprocessor listing, duplicate scanning, import/download structural validation, and deletion now handle both suffixes.
- Local verification passed: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`.
- APK SHA-256: `C96C8BD2E1B3038A6EA2256098F68234DA9620B41DA83465AC8344602240D0A2`.
- This is a build/install-path correction; it does not change the explicitly unverified physical-device and real-model inference items.

## Current baseline

- Branch: `fix/v16.1-core`
- Latest local source commit: `3476872` (`feat: import depth and pose preprocessors`)
- Latest remote source commit: `51daaac3bea6090339521d91db8cdaf74a9d6bff`
- Engine baseline: stable-diffusion.cpp `dee497f4df67786a24a30b46176ebc188f247192`
- Working environment: project-local Android SDK, NDK `27.2.12479018`, CMake `3.22.1`, Gradle `8.9`

## 2026-11-30 latest verification

- OpenPose preprocessing now has a TensorFlow Lite CPU path using the verified lightweight 18-keypoint body model. The path is compile/package verified; physical device inference is intentionally not run.
- Latest local verification after this change: 77 unit tests passed with 0 failures, Lint passed, ARM64 CMake/native build passed, and APK packaging passed.
- Latest APK SHA-256: `82D5AA62CD2EC39E6B8A9CFD818ECDC3C8CFC3DAB4943372085E5CD943EBDCCC`.
- APK includes `liblocalcanvas_native.so`, ONNX Runtime, and `libtensorflowlite_jni.so` for ARM64.
- OpenPose scope is single 18-keypoint body preprocessing only; multi-person, hand/face landmarks, and device runtime remain unverified or unimplemented.
- The current catalog stores MiDaS as `midas-depth-small.onnx` and Lightweight OpenPose as `openpose-lite.tflite`; the mixed-format installation path is covered by `ModelStatusTest`.

- LoRA dataset picker accepts images plus optional same-basename `.txt` sidecar captions.
- Added the verified SD1.5 Depth ControlNet checkpoint to the model catalog (HTTP 200, 722,598,642 bytes, SHA-256 `dc7050b6b43d09158d076a3fefd0c8334aa94dabec009260850ad0bda31bdd69`). The Depth preprocessor runtime is still not bundled, so installing this checkpoint alone does not enable Depth generation.
- Added ONNX Runtime Android and a real MiDaS v2.1 Small ONNX depth-preprocessor path. The catalog now manages the 66,389,153-byte preprocessor model with verified SHA-256 `a97c4f93e8066900cb3874048071c8bc2442ff28c844e4aee2b48bc8ecf2861d`; Depth UI execution requires this model to pass integrity inspection. This is compile/package verified, not physical-device runtime verified.
- Sidecars are read as UTF-8, normalized, matched case-insensitively by basename, and never passed to the bitmap decoder.
- Local commands passed: `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` with `--no-daemon --max-workers=1`.
- Unit-test result: 68 tests passed, 0 failures, 0 errors.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- APK SHA-256: `CE3F7D8B9A86284CB38640982ED03C4C2008517C15BA44F83943847AC51E72C6`.
- Remote branch update: commit `ccb7ae56c9b15d1309a9323e02ac05fe615a8437`.
- This does not implement AI autocaptioning or native LoRA training; those remain explicitly partial.

## 2026-11-30 Direct Conv verification

- Direct Conv is now an explicit advanced setting, default OFF for stability.
- The value is persisted in generation queue JSON and passed through Java JNI to native `vae_conv_direct`.
- The legacy `nativeGenerate` wrapper passes the new parameter with the safe OFF value.
- `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` passed locally; 68 tests, 0 failures.
- APK SHA-256: `42D1276E30A739F136F3FB825C8E14D2EE61F3173532CBBE32165BD042B4B51F`.

## 2026-11-30 verified model catalog

- Verified six public Hugging Face catalog URLs with HTTP HEAD `200 OK`.
- Updated catalog byte sizes and SHA-256 values for SD1.5, SDXL, both VAE entries, IP-Adapter SD1.5, and CLIP Vision H/14.
- Added regression coverage so the catalog values cannot silently drift.
- Local command `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` passed with 69 tests.
- APK SHA-256: `5F131727A67E0BA042BC7251DBC8CC3B7D9F029D508ACC7B1FB09D1818D33BCA`.

## 2026-11-30 CI runner note

- Actions run `46323329604` was cancelled after its runner stopped updating during SDK installation.
- No CI APK artifact or CI SHA is claimed for that run; the local build remains authoritative.
- The source and local release are preserved while the workflow installation path is investigated separately.

## Completed in this session

- Installed the required Android SDK packages in `.android-sdk/`.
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

## Current verification baseline

- Local command `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: PASS; 64 tests, 0 failures, 0 errors.
- Latest local APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Latest APK SHA-256: `F41B5453D5A4D015AD13EDEB21DDC5E7C683C6693A5A2111EA19B40248351E34`.
- Latest release: `v19.0-local-20261130-modelcheck`.
- Model import now rejects exact duplicates by size and SHA-256 before atomic replacement; different files remain importable.
- Gallery generation metadata preserves original IP-Adapter and ControlNet source paths separately from temporary inference files.
- GitHub Actions remains unreliable in this environment because recent external runners were cancelled; no CI success is claimed for the latest checkpoint.

- Local Java/unit-test baseline: 31 tests pass, including coordinate-transform regression tests.
- The latest validated local APK was built from commit `3779daf6b6493f27dfae9488dfa3f1b1f8903264`.
- Webtoon segmented PNG export uses a bounded 32 MiB pixel-buffer budget and atomic storyboard backup/restore.
- Model download resume is verified for HTTP 200/206/416, strong ETag changes, SHA-256 mismatch, and corrupt payload rejection.
- Model status inspection distinguishes missing, downloading, corrupt, hash mismatch, missing dependency, and structurally ready.
- Download resume metadata accepts either a strong ETag or Last-Modified validator and rejects mismatched partial responses.
- `MaskCoordinateTransform` provides tested original-image ↔ viewport mapping with fit, zoom, and pan math.
- `MaskCanvasView` now applies two-finger zoom/pan and inverse viewport coordinates while drawing masks.
- Webtoon scenes can import an external image into project-private storage and persist the scene reference.
- PNG/JPEG webtoon segment export now reports progress and supports cooperative cancellation with cleanup.
- LoRA training projects now store dataset image paths, captions, trigger words, rank, steps, learning rate, and validation state.
- LoRA projects now accept multiple image selections, copy verified image files into project-private storage, and assign default captions from the trigger words.
- Prompt Studio now exposes offline random tags, prompt mixing, and an explicitly approximate token estimate.
- Character profiles now preserve action/target relationships and normalized composition regions without claiming independent regional engine control.
- Director CPU previews now include sketch and color-grade operations, explicitly labeled as non-AI previews.
- Gallery supports selecting two images for side-by-side preview and PNG metadata difference inspection.
- DGL/IP-Adapter graph construction and JNI safety checks are covered by source tests; actual model inference is not claimed without model execution.

## Resume point

1. Re-run complete local Java/unit/lint/APK verification after source changes.
2. Finish only source-verifiable editor, project, gallery, and model-management gaps.
3. Keep engine-supported reference, ControlNet, and multi-character paths separate from UI/data-model support.
4. The current generation ABI accepts one ControlNet model and one control bitmap per job. Multi-ControlNet configurations are now persistable and validated, but simultaneous native application remains blocked until the engine exposes a multi-input contract.
5. Parameter comparison queues real existing generation jobs with validated Steps/CFG variants; it does not synthesize comparison results without a model.
6. Director CPU filters now save results in the gallery with explicit non-AI metadata. Reference presets support five roles and multiple images, but the existing IP-Adapter execution contract still determines how many are actually consumed.
7. XYZ comparison now expands Steps, CFG, and Seed as a bounded Cartesian plan. Sampler, scheduler, checkpoint, LoRA weight, denoise, ControlNet weight, and IP-Adapter strength remain fixed by the current screen and are not falsely advertised as comparison axes.
8. The IP-Adapter DGL builder now receives the queued job sampler and scheduler instead of hard-coding `dpm++2m`/`karras`; graph source validation covers custom values. Native DGL execution still requires an Android runtime with compatible installed model files.
9. A real CPU-host DGL build was attempted twice. CMake/Ninja configured far enough to invoke NDK Clang, but the Windows host linker could not find system libraries (`kernel32`, `user32`, `msvcrt`, `libgcc`). See `DGL_HOST_VERIFICATION.md`; this is recorded as `HOST_BUILD_BLOCKED`, not as a successful DGL run.
4. Keep runtime/model/device evidence separate from compile-time evidence in the reports.

## Latest verified checkpoint (2026-11-29)

- LoRA resumable download checkpoint: local commit `cfd10bb`; remote branch commit `4fc36489941b3d63b62a68bb02afa16d5d1f97a4`.
- LoRA cancellation preserves only a resumable partial file and metadata; completed downloads are validated and atomically activated. The latest Actions run is `46249241632` and remains in progress until CI finishes.

- Source: `91a88a9d0b24146a37d5146f864124863450b692` (`fix/v16.1-core`).
- Local `:app:testDebugUnitTest` passed with 41 tests; `:app:assembleDebug` passed with ARM64 native CMake output.
- Local APK SHA-256: `ACE2B7E3A929A3FBB0A427C4B3A53E911C799EF7F4D11EB7894D897E667C5631`.
- Native generation now retries a failed Vulkan diffusion operation on a newly created CPU context when the request enables fallback. This is source/build evidence, not physical-device runtime evidence.
- IP-Adapter plus one ControlNet now has an official DGL composition path with named reference/control tensor inputs. Multi-ControlNet remains unsupported by the current one-slot native ABI.
- Prompt Studio custom tags and favorites are persisted and exposed in autocomplete. Token count remains approximate and is not reported as model-tokenizer exact.
- Remote APK Actions run `46248266018` is still in progress at the time of this update; no final CI SHA is recorded until it completes.

## Continuation checkpoint

- LoRA download cancellation/resume and normalized deletion paths are implemented and locally compiled.
- Depth preprocessing explicitly rejects missing real vision models instead of passing a luminance proxy to ControlNet.
- Gallery sorting was added for recent, oldest, name, and favorites order.
- Local verification passed: 43 unit tests and ARM64 `assembleDebug`.
- Local APK SHA-256: `2E8B00323741B82401770A27C38548F0AFC2B6C8A62E8786B5FB7DA9A6D2EA26`.
- Latest remote Actions run for the gallery checkpoint: `46251795515`; it is still running at the time of this update.

## 2026-11-29 native recovery checkpoint

- `nativeUpscale` now retries a failed Vulkan upscaler operation with a newly created CPU upscaler, preserving the input tensor and reporting both backend failures when both attempts fail.
- `GenerationQueue.commonRoot` now includes all queued ControlNet model paths before invoking the DGL file-access policy.
- Local verification: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2` — PASS; unit tests and ARM64 native CMake build succeeded.
- Local APK SHA-256: `6A0B62662001B6DEAA9419C1D0E1BBB72D2D9F41AAAB2EF47619BABE3E7F433D`.
- Physical-device Vulkan/CPU fallback and real model inference remain unverified by request.
- The editor now includes a clearly labeled CPU background-removal utility based on border-connected color distance; it is not presented as AI segmentation.

## 2026-11-29 latest CI checkpoint

- Source: remote `fix/v16.1-core` commit `d4913ba52d6e905b808100f87ee3981f03a3921f`.
- GitHub Actions: [46276239039](https://github.com/deca19/LocalCanvas/actions/runs/46276239039) — SUCCESS.
- CI APK artifact: [15315949514](https://github.com/deca19/LocalCanvas/actions/runs/46276239039/artifacts/15315949514).
- CI APK SHA-256: `9bb6c3097733c7a7e4b3bd11a7efcf200355cc2e6d080eb57fedbaf262df8b77`.
- CI verified Java/resources, native C++/JNI, 20 unit-test cases, Lint, ARM64 ELF, Vulkan linkage, APK integrity, and artifact upload.
- Local APK after the same source changes: `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `80080F3097126C11414C8DE797E8FCF551996F89C9128B7C1C4A9C3082C0E46C`.
- The editor now has a bounded bitmap history for image-level rotate/crop undo and redo, separate from the existing mask history.
- GenerationQueue persistence now stores and restores the full engine configuration rather than only prompt, dimensions, and seed; a regression test covers LoRA, ControlNet, IP-Adapter, Hires, sampler, and scheduler fields.

## Latest queue-persistence CI checkpoint

- Source: remote `fix/v16.1-core` commit `089d59bed4c2b9a625c82743c085f3af4f90fb1b`.
- GitHub Actions: [46279098336](https://github.com/deca19/LocalCanvas/actions/runs/46279098336) — SUCCESS.
- CI APK artifact: [15316939213](https://github.com/deca19/LocalCanvas/actions/runs/46279098336/artifacts/15316939213).
- CI APK SHA-256: `7abeb9f25dd447d35f323ea7d9947094bf32aad1b0bcf3a39ffc578930dd3e1a`.
- Local APK SHA-256: `DB782AD92493591DC635B9868DA81A4F6A149423363181BEFD72D1F993B34334`.
- The queue persistence regression test passed with the existing suite; Java/resources, C++/JNI, Lint, ARM64 ELF, Vulkan linkage, APK integrity, and artifact upload also passed in CI.

## Latest gallery organization checkpoint

- Local commit `4aa8e9d1b514621c63c62ed3e0b5fb98172e2fad`: gallery folders are persisted in SharedPreferences, folder names are normalized and bounded, folder filtering is supported, and image detail dialogs can assign folders.
- Local commit `69d0e12e13769a58da74bb2bd12c247169798f9d`: gallery multi-selection and asynchronous MediaStore batch export were added. Existing two-image comparison remains separate.
- Local verification after both changes: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 native CMake build included.
- Latest local APK SHA-256: `924B45EF75B8A298BC58F2FC12C8BB3545AF04EC3B91CACF7AC588C744B48E6B`.
- Remote commits: folder organization `ad38b0a444f5888b95900e12b5851fadaa6dca76`, batch export `b86a360315aaf7b04be44a5b545916c211d774a0`. Actions runs `46280421308` and `46280957388` are in progress; CI APK hashes are recorded only after completion.

## Latest webtoon editor checkpoint

- Local commit `71532b3b4e9c4857340e46a322195b7c9b4219f8`: scene editing now exposes bubble X/Y, text size, dialogue, SFX, and spacing; values are clamped before persistence and round-trip tested through scene JSON.
- Remote source commit: `7907766cf64b4706da1c19b112b7e2466dd9f64d`.
- Local verification: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 native CMake build included.
- Latest local APK SHA-256: `12B02D5084B10D82A6A51423BABAFDF94D2708DABF0D44E51DBAE20DE08FB9D4`.
- Actions run `46281865502` is in progress; its CI APK hash will be recorded after artifact verification.

## Latest per-scene generation checkpoint

- Local commit `cacf70f132c1f3a0136ac1c7d7113ee66ae8208a`: webtoon scene negative prompt, character profile reuse, and model ID now feed the actual generation form and queue. This is prompt/profile reuse, not independent regional generation.
- Remote source commit: `c7f841e941761f7b17fe0222fccd34e5fb3cfab1`.
- Local verification: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS.
- Latest local APK SHA-256: `91B2DF1209A2C504147CD23D83EF6D7CE9DAB001AC02AEBEC46F81DD61A0D1BD`.
- Actions run `46282346377` is in progress; physical-device and real-model runtime validation remain excluded.

## Latest generation metadata restore checkpoint

- Local commit `92aa9aff710e37d171d86f7cbaef5b910f655059`: generated PNG metadata now records and restores model/VAE IDs, dimensions, batch, CLIP Skip, sampler, scheduler, and Hires state in addition to prompt, Steps, CFG, and Seed.
- Remote source commit: `ecde56a70b5ee24c875f1890d505ff66e2c7ab9d`.
- Local verification: `./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS.
- Latest local APK SHA-256: `F20C7A73CB7DF786DDEF8DC12ADADB0B3A617802A51FFC7FFDE1D9B019ED391E`.
- Webtoon editor CI run `46281865502` — SUCCESS; artifact `15318543142`; CI APK SHA-256 `d59877e0ea4511135217b104fd9f55a61f17d3d8b85b6194d66b8fb636fd671d`.
- Metadata-restore CI run `46282714130` is still in progress.

## Latest queue retry checkpoint

- Local commit `9419f757a766d4aecd6e4d60a0c15785fc585874`: failed/cancelled queue history entries can be re-submitted with their complete persisted configuration, and the queue screen exposes a real retry action.
- Remote source commit: `b14d7ae02866b9ffdd8c9b0c757ee6c7c7c0277d`.
- Regression test `failedJobCanBeRetriedFromHistory` passes; local Java/Lint/ARM64 APK build passes.
- Latest local APK SHA-256: `E80EB3CA3E91DE674F78765F61A4E47A26393AA43E12C13C3D44CFC79BE67077`.

## Latest queue persistence safety checkpoint

- Local commit `8fe7c14f6f6862840b683cd2c4dcd45fdd75c85f`: generation queue persistence now writes to a temporary file and atomically replaces the target, with a filesystem fallback and cleanup test.
- Remote source commit: `871af075f6829b5c2d88b5b2284b69d713d0edf7`.
- Local verification: `:app:testDebugUnitTest`, `:app:lintDebug`, and `:app:assembleDebug` — PASS; ARM64 native build included.
- Latest local APK SHA-256: `FBC52360BF945DDFE972A9CFAF2EBD555A7A42E71F5C716062CEF319061AC157`.
- Actions run `46283623524` is in progress; CI hash will be recorded after artifact verification.

## Latest editor-history CI checkpoint

- Source: remote `fix/v16.1-core` commit `47878ec76c12be553795e08a74f0091c79f37f05`.
- GitHub Actions: [46277577080](https://github.com/deca19/LocalCanvas/actions/runs/46277577080) — SUCCESS.
- CI APK artifact: [15316739522](https://github.com/deca19/LocalCanvas/actions/runs/46277577080/artifacts/15316739522).
- CI APK SHA-256: `4623ade0468db8b7e53f8dafc8bc6dca2dc67bd7355a024db7c820e42c23acab`.
- Local APK SHA-256: `D1FA1672E2250A5D74BF7C37411141AE86FBBBECF7A7B381EEEE4830BD1A7321`.
- CI verified Java/resources, C++/JNI, unit tests, Lint, ARM64 ELF, Vulkan linkage, APK integrity, and artifact upload.

## V19.0 continuation checkpoint — backup state coverage

- `StorageCenter` backups now include `gallery_meta` (folder/favorite metadata) and the persisted `queue_pending.json` payload when present.
- Restore writes the queue payload through the same atomic replacement path and safely skips corrupt backup files, so queue state is available after the next app start.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `F4BEF625F4FFF473E5D27F4438BCCF60C129479C8880980CB0BCB0724CE1C823`.
- Physical Vulkan/CPU-fallback execution remains excluded from validation; real model inference is not claimed.

## V19.0 continuation checkpoint — diagnostic report sharing

- Added a real Android share-sheet action for the privacy-sanitized diagnostic report. The report is still written to the app cache first, then its text is shared through `ACTION_SEND`; no private paths or raw prompt/model files are included.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `0E375EB10ED1A9842E8D3CBE8FF9C5F46772D30875FB4FF92B3F15D39C58011A`.

## V19.0 continuation checkpoint — idle queue restore

- Added `GenerationQueue.reloadFromDiskIfIdle`, allowing a just-restored backup queue to load without restarting the app when no job is running or pending.
- Active or already queued work is never overwritten; the settings screen reports that the restored queue will apply on the next app start in that case.
- Added a regression test for successful idle reload and rejection while pending work exists.
- Local verification: 52 JVM tests, `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `E7EF4B565733BAF62C3A2FD4430C7397AEB5760A6B814841C83701ABF4C0B659`.

## V19.0 continuation checkpoint — editor resize control

- Added an editor resize dialog with bounded width/height input (64–4096 px).
- The operation uses the existing bicubic image transform, is labeled as a normal conversion rather than AI upscaling, and enters the existing image Undo/Redo history.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `70AA6D62FD202A4E6478439004D3249989CEE6AC335FD3159B4E9492482CC262`.

## V19.0 continuation checkpoint — webtoon panel image layout

- Webtoon scenes now persist image X/Y offset and scale in scene JSON.
- Strip and segmented exports apply the saved layout, with bounded values (offset ±1.0, scale 0.25–4.0); legacy scenes default to the previous centered full-panel layout.
- Scene editing exposes the three layout controls and scene duplication preserves them.
- Added scene JSON round-trip regression coverage.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `06C028E4CA1F29230F51C57C08D7B4A38D065ECD4F0FB11960FAA4C1F2240EBC`.

## V19.0 continuation checkpoint — persistent gallery thumbnails

- Gallery thumbnails now use a bounded in-memory LRU plus a disk PNG cache under the app cache directory.
- The cache key includes the source path, file length, source modification time, and requested dimensions, so replacing an image naturally invalidates the derived thumbnail.
- Disk writes use a temporary file and sync/rename with a copy fallback; cache cleanup never removes gallery images or metadata.
- Added a regression test covering source and dimension changes in thumbnail keys.
- Local verification: `:app:testDebugUnitTest --tests com.localcanvas.app.StorageAndStudioTest --no-daemon --max-workers=1` — PASS.
- This change does not claim physical-device performance or thermal behavior.

## V19.0 continuation checkpoint — thumbnail cache storage budget

- The gallery disk thumbnail cache now has a 32 MiB derived-data budget and removes the oldest thumbnails when the limit is exceeded.
- Only cache PNGs are removed; gallery originals, folders, favorites, tags, and PNG metadata are never touched.

## V19.0 continuation checkpoint — generation-screen ControlNet input

- The generation screen now accepts a ControlNet type, a persisted reference image, and a 0.00–2.00 strength slider.
- Canny, Lineart, SoftEdge, Scribble, and Tile inputs are preprocessed off the UI thread and passed into the existing native ControlNet queue path.
- Depth and OpenPose continue to fail explicitly until their real vision preprocess models are installed; a raw image is never mislabeled as a pose/depth map.
- IP-Adapter + ControlNet remains rejected where the current DGL graph does not support that combination.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `8968CBF91EEBF2F47DD232FAA44CD509ACABD4F02A75647F618E37E59FB6E11A`.

## V19.0 continuation checkpoint — installed model export

- Added a real Android document-export flow for installed checkpoints, VAEs, ControlNet models, IP-Adapter assets, image encoders, and upscalers.
- Export streams the original file to a user-selected destination while holding a read lease, so active generation/import/delete operations cannot race the copy. The copied byte count is checked before reporting success; the installed model is never overwritten or moved.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `CA4DD2C5C51085322E978037A35179A8BBA0747D38D6B3AE26055630E931DD6E`.

## V19.0 continuation checkpoint — generation-screen multi-ControlNet DGL input

- The generation screen can now select 2–8 control images, assign a ControlNet type to each input, persist the selection, and resolve one installed compatible model per type.
- Each input is preprocessed off the UI thread and passed as an ordered `Bitmap[]`-equivalent temporary-file array with matching models, types, and strengths to the existing multi-ControlNet DGL queue path.
- Unsupported combinations (IP-Adapter, LoRA, Hires.fix, or Img2Img) are rejected before queue insertion. Depth/OpenPose still fail explicitly when their real preprocess model is unavailable.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `B46A3F7171F96700D9C1C320F037CF057DEF65555DCB8F7F9278A2663D442772`.

## V19.0 continuation checkpoint — LoRA training package export

- LoRA projects can now export a self-contained ZIP containing `project.json`, copied training images, and a relative-path `metadata.jsonl` manifest.
- Duplicate or unsafe image names are normalized and disambiguated. The archive is written to a temporary file before atomic replacement.
- This prepares data for an external trainer only; no Android-native LoRA optimization or checkpoint generation is claimed.
- Targeted `LoraTrainingProjectTest` passed, including ZIP contents and duplicate-name coverage.

## V19.0 continuation checkpoint — ControlNet input mode isolation

- Switching between single and multi-ControlNet inputs now clears the other mode's persisted references and types, preventing stale controls from being silently reused.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.

## V19.0 continuation checkpoint — generation metadata restoration

- Gallery generation metadata now records LoRA paths/weights, ControlNet type/strength, and IP-Adapter usage/strength alongside the existing prompt and sampler settings.
- “설정 복사/재생성” restores only currently installed LoRAs and currently available reference inputs; missing files are not silently recreated or enabled.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.

## V19.0 continuation checkpoint — legacy metadata compatibility

- Older gallery PNG metadata without the new LoRA/ControlNet/IP-Adapter fields now leaves the current app settings unchanged instead of disabling active assets.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.

## V19.0 continuation checkpoint — expanded prompt catalog

- Expanded the offline prompt catalog with safe categorized tags for character details, actions, atmosphere, rendering, camera, environment, weather, fantasy, and technology, plus Korean search mappings.
- Added a regression test requiring at least 400 unique catalog tags and rejecting empty or duplicate entries.
- Targeted `PromptStudioCatalogTest` passed; full APK verification follows.

## V19.0 continuation checkpoint — director preview history integration

- CPU Director previews (sketch, lineart, color grade, grayscale, invert, sharpen, denoise, and connected-color background removal) now become the current editor source after completion.
- The result is pushed into the existing image Undo/Redo history, while the exported PNG remains a separate gallery item with `ai=false` metadata.
- This keeps CPU filters distinct from AI generation and makes the editor history behavior consistent across transforms and previews.

## V19.0 continuation checkpoint — webtoon panel gesture layout

- Added a real webtoon panel preview with one-finger drag and two-finger scale gestures.
- Gesture values update the same normalized X/Y/scale fields used by `ProjectManager` export, so the preview and PNG/JPEG output share one coordinate contract.
- Legacy scenes without an image remain numeric-editor only; no image generation is implied by the gesture view.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `FA52E9405A91E409C1E866C59472EFCB5865D361327EFD4D29670AB062C0AD44`.

# 2026-11-30 DGL model-family guard

- New IP-Adapter and multi-ControlNet DGL jobs are allowed only for SD 1.x checkpoint metadata; SDXL/FLUX is rejected because the current graph uses SD1 contracts.
- Full JVM suite passed with 80 tests and 0 failures/errors.
- Actions `46376763880` produced an ARM64 APK with SHA-256 `03749779D6A21DBB29626CF69F33203C231860EF0DE7D9B642A2AADD3C248670`.
- This is a compatibility guard, not a claim that SDXL IP-Adapter or real-model DGL inference is complete.

# 2026-11-30 generation-queue numeric validation

- Restored or newly queued jobs now validate numeric generation settings before any native call, including model dimensions, Steps, CFG, denoise strength, LoRA weights, ControlNet strengths, and IP-Adapter strengths.
- Full JVM suite passed with 80 tests and 0 failures/errors.
- Actions `46375175765` produced an ARM64 APK with SHA-256 `060DB48EFFFB022D8642F8F2BA678C3DD0F9EFE6B1CF1932BD13EDBB454FBFA5`.
- This improves input safety only; it does not claim physical-device or real-model inference.

# 2026-11-30 IP-Adapter input-boundary fix

- Single-reference IP-Adapter DGL graph generation now rejects non-finite (`NaN`/infinite) strength values before graph creation.
- Added a regression test; the full JVM suite remains 80 tests with 0 failures/errors.
- Actions `46373627328` passed and produced an ARM64 APK with SHA-256 `A40F9A392F384FA9FFED4744A7177B58C6111FE1E2D6B4497CBE94DA56F2FAA0`.
- This is an input-validation fix only; real model inference and physical-device Vulkan tests remain unclaimed.

# 2026-11-30 current workspace regression verification

- `:app:testDebugUnitTest --no-daemon --max-workers=1` completed successfully.
- 80 unit tests passed with 0 failures and 0 errors.
- No physical-device or real-model runtime claim is changed by this JVM-only check.

## V19.0 continuation checkpoint — comparison sampler axes

- Parameter comparison generation now accepts validated comma-separated sampler and scheduler lists in addition to Steps, CFG, and Seed.
- Each comparison variant temporarily sets its own sampler/scheduler before enqueueing, so the values are captured in the individual `GenerationQueue.Job`.
- Unsupported sampler or scheduler names are rejected before jobs are added; the existing 32-job cap applies to the full Cartesian product.
- Added unit coverage for sampler/scheduler expansion and invalid-choice rejection.
- Targeted `GenerationComparisonPlanTest` passed; full APK verification follows this checkpoint.

## V19.0 continuation checkpoint — LoRA architecture compatibility gate

- Active LoRA entries are now checked against the selected checkpoint architecture before a job is enqueued.
- SD 1.5, SDXL, and FLUX/DiT compatibility is normalized from the stored model metadata; unknown or mismatched architectures are rejected with an explicit message.
- Added unit coverage for matching, mismatched, and unknown architecture combinations.
- This gate does not claim that a compatible LoRA has been runtime-tested on a physical device; native/model inference remains separately tracked.
## Latest continuation — multi-reference IP-Adapter

Implemented and locally verified a multi-reference IP-Adapter path. The Android picker can import up to 16 images, the queue stores each reference as a temporary PNG, and JNI passes named Bitmap inputs to a DGL graph that independently encodes and applies each reference. This is an actual engine graph path, not a prompt merge.

The path intentionally rejects ControlNet/LoRA/Hires.fix/Img2Img combinations until an engine graph supporting those combinations is implemented. Physical-device Vulkan, CPU-fallback-after-Vulkan, and real model inference remain excluded from validation by request.

Latest local build: `app/build/outputs/apk/debug/app-debug.apk`  
SHA-256: `C67813792E5E25AF6E1E447EA2196A2CF1ABF3FD6E2C056991E49B496245A521`  
Verification: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2` — success; ARM64 CMake native build included.

Latest final-head CI: [Actions 46254353135](https://github.com/deca19/LocalCanvas/actions/runs/46254353135) — success. CI APK SHA-256: `df4b87836e15946e3c2d597da9899a0ed9102ba06af8242a2d3532c9d1b5caae`. CI completed Java/resources/C++/JNI compilation, Lint, ARM64 ELF, Vulkan linkage, APK verification, and artifact upload.

Latest multi-ControlNet source CI: [Actions 46256378458](https://github.com/deca19/LocalCanvas/actions/runs/46256378458) — success. APK SHA-256: `a441193c6cbf536c871bbd7f84e7413e0ee0d025d16a1da6ed0aa2af212f29e1`.

Final queue-wiring CI: [Actions 46273290480](https://github.com/deca19/LocalCanvas/actions/runs/46273290480) — success. APK artifact `15315566348`; APK SHA-256: `1816d889b6dc74c340976048ffae1051dbd371bc944b592893459d7653cba03d`.

## Latest continuation — multi-ControlNet gallery restoration

- Generated PNG metadata now preserves the complete multi-ControlNet binding: model paths, preprocessed input paths, per-input type, and per-input strength.
- Gallery setting restoration validates that every saved control image still exists before enabling the multi-input state; missing files leave the multi-input state disabled instead of creating a broken job.
- Multi-ControlNet generation now carries persisted strengths, using `0.8` for legacy settings instead of passing zero-strength values.
- Existing single-ControlNet metadata remains backward compatible.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.

## Latest continuation — prompt weight control

- Connected the existing `PromptStudio.applyWeight` implementation to the generation screen with a 0.25–2.00 seekbar dialog for the current comma-delimited tag.
- The weighted tag replaces only the active prompt segment; other prompt segments remain unchanged and the normal prompt history/autocomplete flow is preserved.
- Local verification after this UI change: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Local APK SHA-256: `3009FF4360B2B8A6A955111DF10F01B8DEDE27AD795824259A41EF6CBAD97F39`.

## Latest continuation — per-input ControlNet strength UI

- Added a generation-screen dialog for configuring each multi-ControlNet input strength independently in the range `0.0..2.0`.
- Values are persisted with the multi-input references and are passed into the DGL request in input order; legacy multi-input settings default to `0.8`.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Local APK SHA-256: `27C59A3AD19A8E5B48032F63969CC982715BBA69D13E2B4197ED3F4D060C7BC7`.

## Latest continuation — prompt history restore UI

- The existing prompt history store is now exposed in the prompt preset dialog as a recent-use list, limited to the ten newest entries.
- Selecting a history entry restores the prompt into the generation editor without overwriting the negative prompt or generation settings.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Local APK SHA-256: `BCB8225FA7C35E7CC4ED40D970C0A0C510B7EC632E72EFEE6B859AFCE673D7E3`.

## Latest continuation — editor palette control

- Added an editor palette dialog that extracts six representative colors from the current image and lets the user choose one for a restrained CPU color-grade pass.
- The output enters the existing editor Undo/Redo history and gallery, with `palette=...;ai=false` metadata so it is not confused with AI style transfer.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Local APK SHA-256: `7E4F7347A2BFE67AE68E42CF10B98361AB651FBB2D50A8FF9DCE7C92D2EBF875`.

## Latest continuation — secure webtoon project archive restore

- Added a project ZIP restore action that stages the user-selected document before import and cleans both staged and partial files on success or failure.
- Restore rejects absolute paths, backslash traversal, canonical-path escapes, more than 10,000 entries, more than 1 GiB of uncompressed data, and archives without `storyboard.json`.
- Valid archives are extracted into a temporary project directory and atomically moved into the app project root under a collision-safe name; existing projects are never overwritten.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Latest local APK SHA-256: `890C1000B441052CEEA9AE7F4F7F4E22ACAC59783351D420CD9A35F2DEB0A3BC`.

## Latest continuation — reference role metadata

- Reference image import now supports Character, Style, Outfit, Composition, and Color roles and persists the role with each copied reference file.
- The generation screen exposes the role selector and explicitly states that the current DGL path stores role metadata but does not pretend to apply independent role-specific engine conditioning.
- Existing multi-reference input limits and unsupported-combination guards remain unchanged.
- Targeted `:app:testDebugUnitTest` passed after the Java integration; full APK verification follows this checkpoint.
- Gallery PNG metadata now records the selected reference role, and settings restoration validates and reapplies known roles while logging unknown metadata.
- IP-Adapter reference strength now has a 0.00–1.00 UI control, is persisted in settings and gallery metadata, and is passed into the GenerationQueue/native DGL request instead of using a hard-coded `0.8`.

## Latest continuation — complete webtoon project archive

## Latest continuation — per-reference IP-Adapter strength propagation

- Multi-reference IP-Adapter jobs now persist one strength value per reference image and pass the ordered array through queue restoration into the DGL graph.
- The DGL graph applies each reference independently with its own validated strength; mismatched array lengths and values outside `0.0..2.0` are rejected.
- Existing jobs without the new array remain compatible by filling every reference with the legacy scalar strength. The current screen still initializes all selected references from the common slider; role-specific UI selection remains a separate gap.
- Targeted JVM tests passed for weighted graph output and invalid strength rejection.


- Added a project-level ZIP backup action in the webtoon editor.
- The archive contains the storyboard JSON plus all project-local scene images and attachments; it is written to a `.part` file and atomically renamed after completion.
- Export paths are restricted to the app's project root and the dedicated project export directory; existing project data is never moved or deleted.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- Local APK SHA-256: `6E0363D8BA13ACF682785776B71C52A366D5AB91556A010C4AAB2DD8896E4835`.

## Latest continuation — webtoon sequential generation targets

- Webtoon generation jobs now persist an optional project path and immutable scene ID. Completion writes the generated image back by scene ID instead of a mutable scene index or global active target.
- Added an `전체 장면 순차 생성` action. Each non-empty scene is queued as an individual job, preserving its prompt, negative prompt, selected installed model, and destination scene ID while the single-consumer queue performs generation sequentially.
- Added persistence regression coverage for webtoon destination fields in `GenerationQueueTest`.
- Verification: `:app:testDebugUnitTest --tests com.localcanvas.app.GenerationQueueTest` passed. The full build before the test-only change passed; a final APK rebuild is still required after this checkpoint.
# V19.0 LoRA import safety checkpoint — 2026-11-30

- Local commit: `75fbeb2d8e700b1d396c95f806a1c88dab7cff0f`.
- Remote checkpoint: `dd36aba8d4c8b90f85bf7b090e6233c4cfc6ca93`.
- LoRA import now acquires the shared write lease, rejects replacement while queued work uses the file, validates the model payload, rejects exact duplicates by size plus SHA-256, and atomically activates the file.
- Local verification: 65 unit tests, lint, ARM64 CMake/native build, and APK packaging passed.
- APK SHA-256: `8F30A6126C2BEE630E90CA90632F2B51825A4C0965DD649BC507437DD82CC7F5`.
- Actions run `46316586278` was manually dispatched for the remote checkpoint; completion is recorded separately.

# V19.0 LoRA sidecar captions checkpoint — 2026-11-30

- Added deterministic UTF-8 sidecar caption import for training images; existing manual captions are preserved unless overwrite is explicit.
- This improves dataset preparation but does not claim AI auto-captioning or native LoRA training.
- Local verification: 66 unit tests, Lint, ARM64 CMake/native build, and APK packaging passed.
- APK SHA-256: `29E2E876689C288C146FFCC82806CF784793A2EA0E2214F142A57DCDAF9FE69A`.

# Latest continuation — verified ControlNet model catalog

- Added verified public SD1.5 ControlNet fp16 catalog entries for Canny, Lineart, OpenPose, SoftEdge, and Scribble.
- Catalog entries include the exact HTTPS source, expected byte size, and LFS SHA-256; no fabricated download URL was added.
- Historical note: at the earlier catalog checkpoint the OpenPose Android preprocessor was unavailable. The current branch now has a compile-verified lightweight TFLite 18-keypoint body path; physical runtime and broader pose coverage remain pending.
- Local verification passed: 70 JVM tests, 0 failures/errors, Android Lint, ARM64 CMake/native build, and debug APK packaging.
- APK SHA-256: `C95A3A924B71691D683363991857A96E018028130CA4386C0E62F1B878676DF6`.

# Latest continuation — exact ControlNet type selection

- Fixed `ControlNetModelSelector` so a requested preprocessor family is never silently replaced by a different family.
- Added regression coverage for Canny-vs-Lineart rejection and exact Lineart preference.
- Local verification passed: 71 JVM tests, 0 failures/errors, Android Lint, ARM64 CMake/native build, and debug APK packaging.
- APK SHA-256: `6498C52798CEBB9BEFAEF9FE0CFE3234DBDDB129E15636730F2B38F415CE0F5F`.

# Latest CI verification — run 46327975852

- Remote head: `45014a8f0ecba25c52a78058844d8112beb6e430`.
- GitHub Actions completed successfully, including ARM64 native build, Vulkan linkage checks, tests, Lint, and APK upload.
- CI APK SHA-256: `C00B4402EEA515896D5F227740127D5ADF4DFD6ABF1243A49117E29C4E2021C8`.
- Artifact: `localcanvas-v16.1-native-arm64-debug`.
- Physical-device Vulkan, CPU fallback, thermal, battery, and Adreno runtime tests remain intentionally excluded.

## Latest continuation — queue input validation

- GenerationQueue now validates every file-backed input before the native boundary: checkpoint, VAE, ControlNet model and hint, IP-Adapter/encoder/reference, LoRA, Img2Img source, and Inpaint mask.
- Missing edit inputs are rejected instead of silently falling back to txt2img; mismatched multi-ControlNet arrays and per-reference IP-Adapter weights are rejected with actionable errors.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; 73 tests, Lint PASS, ARM64 CMake/native build and APK packaging PASS.
- Local APK SHA-256: `8B39A9351DD14359D1B48CB402A8947078775AE9226CC81D8D8AADA690ACAAF1`.
- Physical-device Vulkan/CPU fallback, thermal, battery, Adreno runtime, and real-model inference remain intentionally unverified.

## Latest continuation — pre-generation model integrity checks

- Generation preparation now runs `ModelManager.inspect()` off the UI thread for the selected checkpoint, VAE, ControlNet, IP-Adapter, image encoder, and multi-ControlNet assets.
- Files that are present but corrupt, hash-mismatched, downloading, or missing dependencies are rejected before queue submission with a visible status message.
- Local verification: full unit tests, Lint, ARM64 CMake/native build, and APK packaging passed.
- Local APK SHA-256: `F40B900DCB492FCA89CC50A22B80A18E42E34FAF6DA043E27A2AF650CE7CF589`.
- Actions `46352773162` was cancelled after the GitHub runner remained in SDK-cache restoration; the local verification above is authoritative for this checkpoint.

## Latest continuation — CI cache reliability

- Removed the repeatedly stalled full Android SDK cache restore from the workflow while retaining Gradle caching through `setup-java`.
- SDK/NDK/CMake installation remains bounded by the existing `sdkmanager` timeouts.
- Workflow success must be re-verified by a new Actions run.

## Latest CI verification — run 46353386562

- SDK installation, stable-diffusion.cpp fetch, Vulkan headers, Java/C++, JNI, Lint, ARM64 ELF, Vulkan linkage, APK verification, and artifact upload all passed after the cache change.
- Unique JVM test set: 73 tests with 0 failures, 0 errors, and 0 skipped in both Debug and Release result variants.
- CI APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15347313715`).
- CI APK SHA-256: `FC8099EDA95B6DB85C2DD5614B9ED4F3DC16E26BCBC467BAEF7F23E22BC4DC6F`.
- Run: https://github.com/deca19/LocalCanvas/actions/runs/46353386562

## Latest combined-conditioning CI verification — run 46364261329

- Remote head: `4a2003e88e561757c3ea5187b32c1ff9d4e42ace`.
- Java/resources, C++/JNI, unit tests, Lint, ARM64 ELF, Vulkan linkage, APK packaging, and artifact upload passed.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15351832049`).
- Remote APK SHA-256: `82645876F0458A3C84F4331EECA87462FCB57CC9AFF3EFD8B1575B680CEF5182`.
- Real-model DGL execution and physical-device inference remain unverified by design.

## Latest continuation — OpenPose tensor layout compatibility

- OpenPose TFLite preprocessing now accepts both common NHWC `[1,H,W,19]` and NCHW `[1,19,H,W]` float32 heatmap layouts.
- Unsupported output rank, data type, or keypoint channel count fails explicitly instead of producing a misleading pose map.
- Added regression tests for both layouts and invalid channel counts.
- Targeted verification: `PosePreprocessorLayoutTest` and `DownloadValidatorTest` passed (20 tests, 0 failures).
- This verifies tensor decoding and error handling only; actual downloaded-model and Android-device inference remain unverified.

## Latest CI verification — OpenPose compatibility APK

- Remote commit: `a82ca9042c43f2fd7d2648b747faee248f231651`.
- Actions `46417539696` passed: 194 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, and APK ZIP integrity all passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15377712648`).
- APK SHA-256: `e31afa98af20e18d945c95c6570248ce9676b0d2267d3d672cd3b42822949094`.
- Real downloaded-model inference and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest continuation — MiDaS output-grid compatibility

- Depth preprocessing now validates the flattened MiDaS output as a single-channel square grid instead of assuming exactly 256×256.
- Common 256×256 and 384×384 exports are accepted and resized to the source image; non-square or undersized tensors fail explicitly.
- Targeted verification: `DepthPreprocessorTest` and `PosePreprocessorLayoutTest` passed (20 tests, 0 failures).
- Real model-file execution and Android-device runtime remain unverified.

## Latest CI verification — MiDaS output-grid APK

- Remote commit: `cb6fa0976d9041a194bad057273f147739d2792a`.
- Actions `46419662028` passed: 198 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, and APK ZIP integrity all passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15378886479`).
- APK SHA-256: `329ea17433ff6c60dc9df36b2e41b2350472b96c44730796b9f5bb64f3aaac2d`.
- Real model-file execution and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest continuation — native IP-Adapter plus LoRA routing

- Single-reference IP-Adapter jobs with active LoRA no longer enter the DGL-only branch that rejects LoRA; they fall through to the native `nativeGenerateEx` contract, which sets both `ip_adapter_image` and `loras` on the same generation options object.
- Hires.fix and Img2Img remain excluded from that DGL bypass because their native combination still requires separate model/runtime verification.
- Added `GenerationQueueTest` coverage for the routing decision; targeted queue tests passed.
- This verifies routing and option contracts only; real IP-Adapter+LoRA model inference remains unverified.

## Latest continuation — MiDaS input-shape compatibility

- Depth preprocessing now reads the ONNX input tensor shape from the loaded model and creates NCHW RGB input at the declared square size; dynamic dimensions use the safe 256px default.
- Unsupported layouts, non-RGB channels, non-square sizes, and oversized inputs fail explicitly.
- Targeted verification: `DepthPreprocessorTest` passed (20 tests, 0 failures).
- This verifies input-shape handling only; actual model-file execution and Android-device runtime remain unverified.

## Latest CI verification — MiDaS input-shape APK

- Remote commit: `6dd5d5e09dbb6a18c8bb47bfcd28cdde807cf805`.
- Actions `46421808349` passed: 202 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, and APK ZIP integrity all passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15379772656`).
- APK SHA-256: `1e3f2a2a5a6e85b4e56aa5bc81e6ff90d90af6c70dd1ff03ab40968ca3cd0e1d`.
- Real model-file execution and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest CI verification — native IP-Adapter plus LoRA routing

- Remote commit: `ddaf50ac84aebd7fea375e9686f35d1df65d6e11`.
- Actions [46424700469](https://github.com/deca19/LocalCanvas/actions/runs/46424700469) passed: 204 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, and APK ZIP integrity all passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15380487710`).
- APK SHA-256: `b3f6e128736b3cf23233d44e68cdca316a6f6e5107e9ef65fdb246afd78b526c`.
- CI Vulkan tool installation now retries official Ubuntu package installation up to three times after transient mirror/network failures.
- This verifies native routing and build contracts only; downloaded-model inference and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest CI verification — IP-Adapter + LoRA + ControlNet routing regression

- Remote source: `4ef7781caeaa7ab10d2d81731f870a17cc755fc0`.
- Actions [46426876470](https://github.com/deca19/LocalCanvas/actions/runs/46426876470) passed: 206 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15383795467`).
- APK SHA-256: `84bb09b6462bd31dacae2c8bc476558e1333a885b574d2e8e098be1796415982`.
- The regression test confirms active LoRA prevents a single-reference IP-Adapter job from entering the DGL-only rejection path; the native ABI remains responsible for the one-ControlNet combination.
- Real downloaded-model inference and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest CI verification — model-store hash propagation

- Remote source: `dc14e953e0c5a377f7fdf5a507fd94f6a25ac1c3`.
- Actions [46429162181](https://github.com/deca19/LocalCanvas/actions/runs/46429162181) passed: 210 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15384583303`).
- APK SHA-256: `09d6561a4ad126e8b9057a1b8f6f7e488ee9565c8bda1ab86aae3b17910c5891`.
- Model-store search results now retain valid catalog SHA-256 values through normal and LoRA downloads; malformed hashes are discarded.
- Real downloaded-model inference and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest CI verification — null-context callback guard

- Remote source: `6347fdae3848cc43098d2f2e23e2f512546a1690`.
- Actions [46431332883](https://github.com/deca19/LocalCanvas/actions/runs/46431332883) passed: 210 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15386845652`).
- APK SHA-256: `ba2c2bf13c4e9acaf4d081cc8dfe409f41c88e43abce68e9827c63bea4648f33`.
- Generation cleanup now guards progress-callback teardown when context creation fails and leaves the existing Vulkan→CPU fallback logic unchanged.
- Real downloaded-model inference and physical-device Vulkan/CPU fallback remain unverified by design.

## Latest CI verification — atomic download reservation

- Remote source: `67dd65c5fafce3ac0caa60c5333434e9a4d925cb`.
- Actions [46433588940](https://github.com/deca19/LocalCanvas/actions/runs/46433588940) passed: 210 tests, 0 failures, 0 errors, 0 skipped; Lint, ARM64 ELF, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload passed.
- APK artifact: `localcanvas-v16.1-native-arm64-debug` (artifact ID `15387326815`).
- APK SHA-256: `1127a6093e7b50a37a875fa18e3ecd5df596d301fd9b51434c927a851a66e9a4`.
- Download coordination now atomically reserves a model ID before publishing active status, preventing concurrent UI events from starting duplicate downloads.
- Real downloaded-model inference and physical-device Vulkan/CPU fallback remain unverified by design.

