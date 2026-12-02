# LocalCanvas V16.1 Build Report

## 2026-12-03 — CI hosted-runner timeout safeguards

- Workflow now bounds Android tool setup to 25 minutes and engine cache restoration to 5 minutes.
- Latest run `46932163958` was cancelled while the hosted runner stopped updating during native compilation; no APK artifact was produced.

## 2026-12-03 — Backup checksum verification

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`: `PASS`.
- Local APK SHA-256: `1BB8606C8A899BC66F996F9C04E5E3CD55142A7EF600C018DF71BA0985C0E23A`.
- The post-change Actions attempts were cancelled after the hosted runner stopped updating during setup; no code compilation failure was reported.

## 2026-12-03 — Persistent diagnostic report storage

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`: `PASS`; 106 tests and ARM64 native CMake passed.
- Local APK SHA-256: `B9BE89C02B743D7C4E944ADFE198D711DA344E7C459238D291BA529DEE23B8A6`.
- GitHub Actions [46928554949](https://github.com/deca19/LocalCanvas/actions/runs/46928554949): `PASS`; artifact ID `15633621320`.
- Official CI APK SHA-256: `f11603f4b8e2f27992b8367f093b90eeda4ba65292db0a9c697ac3ca036cb16a`.

## 2026-12-03 — Atomic Gallery MediaStore export

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`: `PASS`.
- Local APK SHA-256: `FABD8A74E62649881B1C8DBFAB122C6E7A644C8CCD039550F87F87C613BF46F6`.
- GitHub Actions [46926472358](https://github.com/deca19/LocalCanvas/actions/runs/46926472358): `PASS`; artifact ID `15630284958`.
- Official CI APK SHA-256: `44dba0106e2eb7e0cc8c935b648c4d50c4e2260b3d423c8ab70dd3d010704be3`.

## 2026-12-03 — File-based diagnostic report sharing

- Local `:app:assembleDebug`: `PASS`; ARM64 native CMake and APK packaging passed.
- Local APK SHA-256: `504AD64A35B6AA755546C630374A6EC410FC7B347563243956B30F6FBDC7C90E`.
- GitHub Actions [46923972444](https://github.com/deca19/LocalCanvas/actions/runs/46923972444): `PASS`; artifact ID `15630207738`.
- Official CI APK SHA-256: `5f7f7f47efdd90a1c0e9376af7dc41066a8aa69c8e32e0cfe4b538d09b594d6e`.

## 2026-12-03 — One-tap dependency installation and integrity revalidation

- Local `:app:testDebugUnitTest`: `PASS` — 106 tests; `:app:lintDebug` and `:app:assembleDebug`: `PASS`.
- ARM64 native CMake and APK packaging passed. Local APK SHA-256: `C45F23FE314C8101F233807B7588A181B5090020CBA2E04B2DE33B61E872F1BB`.
- GitHub Actions [46921300622](https://github.com/deca19/LocalCanvas/actions/runs/46921300622): `PASS`; 214 tests; artifact ID `15631155120`.
- Official CI APK SHA-256: `d91eed83f3504e5f0b1b571246ebcddc563bc4fe0189491484640429cc0a52ca`.

## 2026-12-03 — JNI conditioning range validation

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: `PASS`.
- 106 tests passed; Java, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `4DF9772F4281EAA96A7CF3CA85527BE9BEF1836C4F5B09BA49F8864D134B8814`.
- GitHub Actions [46915179889](https://github.com/deca19/LocalCanvas/actions/runs/46915179889): `PASS`; artifact ID `15624723478`.
- Official CI APK SHA-256: `b2ff0884eca25868590f1b2a5615129f71000ac87062f43db5832ca5b9f190cc`.

## 2026-12-03 — Preserve multi-ControlNet strengths

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: `PASS`.
- 106 tests passed; ARM64 native CMake and APK packaging passed.
- Local APK SHA-256: `F63712BF0DBB7761233D64A4DBEC6BA34912C2DE53A4190FAF0D80833D32685D`.
- GitHub Actions [46912774000](https://github.com/deca19/LocalCanvas/actions/runs/46912774000): `PASS`; artifact ID `15624901633`.
- CI APK SHA-256: `45D1C9BE54D41EF5E8B9FB1715F9F63CB39CBF9BD7FB3DB2A9C8257B8A01DFBB`.

## 2026-12-03 — Installed model favorite filter

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: `PASS`.
- 106 tests passed; Java, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `7975DBE1D9AF7A438966CC78D9DBD12F7882A44691CE4A18658AC3E826074866`.
- GitHub Actions [46910426056](https://github.com/deca19/LocalCanvas/actions/runs/46910426056): `PASS`; artifact ID `15623050667`.
- CI APK SHA-256: `645BB5606113FAB5E8B269166F86D57C662062D5DEF918E323EEB8BD77AF6625`.

## 2026-12-03 — Installed asset favorites

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: `PASS`.
- 106 tests passed; Java, Lint, ARM64 native CMake, and APK packaging passed.
- Local APK SHA-256: `9510F98786E067D09AA6F3132D81A4ABD0C6E1E7B7CE3E8F3AF98915185C8836`.
- GitHub Actions [46907634881](https://github.com/deca19/LocalCanvas/actions/runs/46907634881): `PASS` on `e9f77ccadd70d7a0e51ada8f7b38d7f75e5de365`.
- CI test count: 212; artifact ID `15620020903`; APK SHA-256: `D5956C773B184EAC0506369D7A51BA8C411BE094B4FD390CB604708908BC7CE4`.

## 2026-12-02 — Persistent model-store favorites

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: `PASS`.
- 106 tests passed; ARM64 native CMake and APK packaging passed.
- Local APK SHA-256: `78B2CD7172189C0B0AD1005DF40515B7559781E6A9BCF61B394A754C98F5C5E5`.
- GitHub Actions `46904081869`: `PASS` after controlled rerun — 212 tests, Lint, ARM64/JNI/Vulkan checks, and APK packaging.
- CI APK artifact ID: `15619111846`.
- CI APK SHA-256: `70d141b919a6ce05f9cc8af85266cc2941f6c432747e62bb5ad91bc7dad370a`.

## 2026-12-02 — Model-store display and filter build

- Local `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`: `PASS`.
- Unit tests: 106 passed, 0 failures/errors/skips.
- ARM64 native CMake and APK packaging: `PASS`.
- Local APK SHA-256: `6AAB419DF904100D1D596045C889734CD5091C7AA372759E8334F64CF1F57CAB`.
- GitHub Actions `46901434140`: `PASS` — 212 tests, Lint, ARM64/JNI/Vulkan checks, and APK packaging.
- CI APK artifact ID: `15617825083`.
- CI APK SHA-256: `b1b5f80838b31936244f599b7fbb0cc46693629221e4a2c5153fb340fb082508`.

## 2026-11-30 — Actions 46435897631

- GitHub Actions: `PASS` — [46435897631](https://github.com/deca19/LocalCanvas/actions/runs/46435897631).
- Source: `4dc14b13ae1b10213f60b2a116a56c8286065612`.
- APK artifact ID: `15388930404` (`localcanvas-v16.1-native-arm64-debug`).
- CI APK SHA-256: `e8fa9226fac1dc6d3a5b43a3d7f7aecace092c0e2f632615beb55bcf785ce02d`.

## 2026-11-30 — Local incremental regression build

- Commands: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: `PASS` — 105 tests, 0 failures/errors/skips; Lint, Java compilation, ARM64 native CMake, and APK packaging passed.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256: `962F20D4CA0B58919A6F92760B8B46FD2FDDD1A6413FECE05DFDE5CE238C4D63`

## 2026-11-30 — Actions 46409972995

- GitHub Actions: `PASS` — [46409972995](https://github.com/deca19/LocalCanvas/actions/runs/46409972995).
- Remote APK artifact: `localcanvas-v16.1-native-arm64-debug` (ID `15375695236`).
- Remote APK SHA-256: `f4181e7374afe2c90813061a528e88682d99dc7137619d12f7638a6c56dd79f8`.
- ARM64 native, JNI, Vulkan linkage, APK integrity, tests, and Lint checks passed.

## 2026-11-30 — LoRA manifest integrity build

- Local incremental `lintDebug` and `assembleDebug`: `PASS`.
- ARM64 native CMake build: `PASS`.
- APK SHA-256: `462A02FDDCC8BE4243C94185715605445C218E2BC56B3482B534F450A55F86FB`.

## 2026-11-30 — LoRA external trainer configuration

- Local incremental build passed with the LoRA trainer-config export and ZIP integration.
- `testDebugUnitTest`, `lintDebug`, Java compilation, ARM64 CMake, and `assembleDebug`: `PASS`.
- APK SHA-256: `0075624C97177891337BAFF8DA9D77985F56500EE3BABB44B7D6CEC22391C867`.
- Physical Vulkan inference remains intentionally unverified.

## 2026-11-30 queue metadata UI APK

- Source: remote commit `d6a44d89c97fa8ce62ecb310b3f5c24bb42e59a1`.
- GitHub Actions [46406278024](https://github.com/deca19/LocalCanvas/actions/runs/46406278024): PASS.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `867335A7D272277E224D8F3125E1ABBDDF1299CE418EB47AA90EE29486CC56AE`.
- ARM64 native libraries, Vulkan linkage, JNI symbols, Java compilation, tests, and Lint passed.

## 2026-11-30 generation priority APK

- Source: remote commit `0baaee5778173589f25f40ad25849ea137af5dbc`.
- GitHub Actions [46404237314](https://github.com/deca19/LocalCanvas/actions/runs/46404237314): PASS.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `C96FE48DEF95468C3FB36C42126027C966108B95C4A9C5BCB1C4B1FCF7C3A7E0`.
- Java/resources/C++/JNI, unit tests, Lint, ARM64 ELF/JNI/Vulkan checks, and packaging passed.

## 2026-11-30 persisted scheduling APK

- Source: remote commit `77ed82844d2a39d7c09787866bf83abc89c83f74`.
- GitHub Actions [46402262025](https://github.com/deca19/LocalCanvas/actions/runs/46402262025): PASS.
- APK artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `27F599C60A272D84F8FEF5A80C85AA64D288671F1D1B5C98216FDF265681BB3B`.
- ARM64 native libraries, Vulkan linkage, JNI symbols, Java compilation, unit tests, and Lint passed.

## 2026-11-30 GIF export and cache-recovery APK

- Source: remote commit `70e42fb112864fa71797ae38af821446f5521b5e`.
- GitHub Actions [46400057465](https://github.com/deca19/LocalCanvas/actions/runs/46400057465): PASS.
- Java/resources/C++/JNI compilation, unit tests, Lint, ARM64 ELF/JNI/Vulkan checks, and APK packaging: PASS.
- Artifact: `localcanvas-v16.1-native-arm64-debug`.
- APK SHA-256: `691F56D28AF1BFD2D5D0A6EF4046CD331E1E454DC88CF2102C7CDE683665941B`.
- APK contains `liblocalcanvas_native.so`, `libonnxruntime.so`, and `libtensorflowlite_jni.so` for ARM64.
- Physical-device Vulkan/CPU fallback and real model inference remain unverified by design.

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
## 2026-11-29 latest incremental build

- Source checkpoint: `91a88a9d0b24146a37d5146f864124863450b692`.
- `:app:testDebugUnitTest`: PASS (41 tests).
- `:app:assembleDebug`: PASS; ARM64 CMake/native library included.
- Local APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Local APK SHA-256: `ACE2B7E3A929A3FBB0A427C4B3A53E911C799EF7F4D11EB7894D897E667C5631`.
- Remote APK Actions for the code checkpoint: `46248266018` (still running when this entry was written).
- Physical Android runtime and Vulkan/CPU fallback execution are not claimed.

## 2026-11-29 CI final checkpoint

- Source: remote `fix/v16.1-core` checkpoint `6a7ba0254ab626f8e9098501560ed10853acf9e4`.
- Actions run: [46251795515](https://github.com/deca19/LocalCanvas/actions/runs/46251795515), conclusion `success`.
- CI APK artifact: [localcanvas-v16.1-native-arm64-debug](https://github.com/deca19/LocalCanvas/actions/runs/46251795515/artifacts/15306920862).
- CI build report: [localcanvas-v16.1-build-report](https://github.com/deca19/LocalCanvas/actions/runs/46251795515/artifacts/15306557397).
- CI APK SHA-256: `8525666DF3CA1F40B4085D3FBB551C09371A4A77E4F7640FB578E2B3C1828EC1`.
- Previous CI verified 42 unit tests, ARM64 `liblocalcanvas_native.so`, Vulkan backend compilation/link checks, and APK packaging. The current local suite contains 43 tests.

## Final-head CI build

- Run: `46254353135`
- Result: SUCCESS
- Commit checked out: `1ead0d9b53a2646679cd7cb1541542881c03fc26`
- APK artifact: `localcanvas-v16.1-native-arm64-debug`
- APK SHA-256: `df4b87836e15946e3c2d597da9899a0ed9102ba06af8242a2d3532c9d1b5caae`
- Verified: Java/resources, C++/JNI, Lint, ARM64 ELF, Vulkan linkage, APK packaging.

## Multi-ControlNet source CI

- Run: `46256378458`
- Result: SUCCESS
- APK SHA-256: `a441193c6cbf536c871bbd7f84e7413e0ee0d025d16a1da6ed0aa2af212f29e1`
- Build log confirms `Use Vulkan as backend stable-diffusion`, `testDebugUnitTest`, `lintDebug`, and `assembleDebug`.

## Final queue-wiring CI

- Run: `46273290480`
- Result: SUCCESS
- APK artifact: `15315566348`
- Build report artifact: `15315292354`
- APK SHA-256: `1816d889b6dc74c340976048ffae1051dbd371bc944b592893459d7653cba03d`
- Build log: Java/resources/C++/JNI, unit tests, Lint, ARM64 ELF, Vulkan linkage, and APK packaging all passed.

## 2026-11-29 local native recovery build

- Command: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2`
- Result: PASS; unit tests and ARM64 native CMake build succeeded.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK SHA-256: `6A0B62662001B6DEAA9419C1D0E1BBB72D2D9F41AAAB2EF47619BABE3E7F433D`
- Source changes: Vulkan-to-CPU retry for native upscaling; multi-ControlNet DGL common-root validation.
- Physical-device runtime and actual model inference: NOT VERIFIED.

## Latest CI build — 2026-11-29

- Run: [46276239039](https://github.com/deca19/LocalCanvas/actions/runs/46276239039)
- Source: `d4913ba52d6e905b808100f87ee3981f03a3921f`
- Result: SUCCESS.
- APK artifact: [15315949514](https://github.com/deca19/LocalCanvas/actions/runs/46276239039/artifacts/15315949514)
- APK SHA-256: `9bb6c3097733c7a7e4b3bd11a7efcf200355cc2e6d080eb57fedbaf262df8b77`
- Verified: Java/resources, C++/JNI, unit tests, Lint, ARM64 ELF, Vulkan linkage, APK integrity, and upload.
- Physical-device Vulkan/CPU fallback, Adreno compatibility, thermal/battery behavior, and real model inference remain unverified.

## Editor-history CI build — 2026-11-29

- Run: [46277577080](https://github.com/deca19/LocalCanvas/actions/runs/46277577080)
- Source: `47878ec76c12be553795e08a74f0091c79f37f05`
- Result: SUCCESS.
- APK artifact: [15316739522](https://github.com/deca19/LocalCanvas/actions/runs/46277577080/artifacts/15316739522)
- APK SHA-256: `4623ade0468db8b7e53f8dafc8bc6dca2dc67bd7355a024db7c820e42c23acab`
- Local APK SHA-256: `D1FA1672E2250A5D74BF7C37411141AE86FBBBECF7A7B381EEEE4830BD1A7321`

## Queue-persistence CI build — 2026-11-29

- Run: [46279098336](https://github.com/deca19/LocalCanvas/actions/runs/46279098336)
- Source: `089d59bed4c2b9a625c82743c085f3af4f90fb1b`
- Result: SUCCESS.
- APK artifact: [15316939213](https://github.com/deca19/LocalCanvas/actions/runs/46279098336/artifacts/15316939213)
- APK SHA-256: `7abeb9f25dd447d35f323ea7d9947094bf32aad1b0bcf3a39ffc578930dd3e1a`
- Local APK SHA-256: `DB782AD92493591DC635B9868DA81A4F6A149423363181BEFD72D1F993B34334`

## Character binding checkpoint — 2026-11-30

- Source: `99719aba056e73513b8fb3d3131dab93f6f0ee46`
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS.
- Unit test result: 63 tests, 0 failures, 0 errors.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK size: 1,163,137 bytes.
- APK SHA-256: `F484D04EBA02F7260D809EABA0BE27167AC12CAAC4F7E7190F3D932FC25885AA`
- Manifest check: versionCode 161, target SDK 35.
- ARM64 ELF check: `liblocalcanvas_native.so` is ELF64 AArch64.
- JNI symbols found: `nativeGenerateEx`, `nativeUpscale`, `nativePreprocessCanny`.
- Vulkan linkage found: `NEEDED libvulkan.so`.
- GitHub Actions `46310546921` was cancelled after the runner remained in the same Gradle step for more than nine hours; no CI APK artifact or CI SHA was claimed for this run.

## Queue input validation build — 2026-11-30

- Command: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1`
- Result: PASS; 73 tests, Lint PASS, ARM64 CMake/native build and APK packaging PASS.
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK SHA-256: `8B39A9351DD14359D1B48CB402A8947078775AE9226CC81D8D8AADA690ACAAF1`
- New validation: all file-backed generation inputs are checked before JNI; missing edit assets and mismatched multi-ControlNet arrays fail explicitly.
- Physical-device runtime and real-model inference: NOT VERIFIED by design.

## Pre-generation model integrity build — 2026-11-30

- Result: PASS; full unit tests, Lint, ARM64 CMake/native build, and APK packaging passed.
- Model selection now performs `ModelManager.inspect()` asynchronously before queue submission.
- APK SHA-256: `F40B900DCB492FCA89CC50A22B80A18E42E34FAF6DA043E27A2AF650CE7CF589`.
- Physical-device runtime and real-model inference: NOT VERIFIED by design.
- Actions `46352773162` was cancelled during SDK-cache restoration; no CI artifact is claimed.

## CI cache reliability update — 2026-11-30

- Removed the large `/usr/local/lib/android/sdk` cache restore that repeatedly stalled before build execution.
- Gradle dependency caching remains enabled through `actions/setup-java`; Android SDK components are installed by the bounded `sdkmanager` step when absent.
- A new Actions run is required to verify the workflow change; no success is claimed yet.

## CI cache reliability verified — 2026-11-30

- Run: `46353386562` — SUCCESS.
- SDK installation, pinned engine and Vulkan headers, Java/resources, C++/JNI, Lint, ARM64 ELF, Vulkan linkage, APK integrity, and artifact upload passed.
- CI APK artifact ID: `15347313715` (`localcanvas-v16.1-native-arm64-debug`).
- CI APK SHA-256: `FC8099EDA95B6DB85C2DD5614B9ED4F3DC16E26BCBC467BAEF7F23E22BC4DC6F`.

## 2026-11-30 — native IP-Adapter plus LoRA CI APK

- Actions [46424700469](https://github.com/deca19/LocalCanvas/actions/runs/46424700469): SUCCESS.
- Tests: 204 passed, 0 failures, 0 errors, 0 skipped; Lint PASS.
- ARM64 native build, JNI symbol checks, Vulkan linkage checks, APK ZIP integrity, and artifact upload: PASS.
- Commit: `ddaf50ac84aebd7fea375e9686f35d1df65d6e11`.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15380487710`).
- APK SHA-256: `b3f6e128736b3cf23233d44e68cdca316a6f6e5107e9ef65fdb246afd78b526c`.
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, Adreno runtime validation, and real downloaded-model inference.

## 2026-11-30 — IP-Adapter + LoRA + ControlNet regression APK

- Actions [46426876470](https://github.com/deca19/LocalCanvas/actions/runs/46426876470): SUCCESS.
- Tests: 206 passed, 0 failures, 0 errors, 0 skipped; Lint PASS.
- ARM64 native build, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload: PASS.
- Commit: `4ef7781caeaa7ab10d2d81731f870a17cc755fc0`.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15383795467`).
- APK SHA-256: `84bb09b6462bd31dacae2c8bc476558e1333a885b574d2e8e098be1796415982`.
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, Adreno runtime validation, and real downloaded-model inference.

## 2026-11-30 — model-store hash propagation APK

- Actions [46429162181](https://github.com/deca19/LocalCanvas/actions/runs/46429162181): SUCCESS.
- Tests: 210 passed, 0 failures, 0 errors, 0 skipped; Lint PASS.
- ARM64 native build, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload: PASS.
- Commit: `dc14e953e0c5a377f7fdf5a507fd94f6a25ac1c3`.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15384583303`).
- APK SHA-256: `09d6561a4ad126e8b9057a1b8f6f7e488ee9565c8bda1ab86aae3b17910c5891`.
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, Adreno runtime validation, and real downloaded-model inference.

## 2026-11-30 — null-context callback guard APK

- Actions [46431332883](https://github.com/deca19/LocalCanvas/actions/runs/46431332883): SUCCESS.
- Tests: 210 passed, 0 failures, 0 errors, 0 skipped; Lint PASS.
- ARM64 native build, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload: PASS.
- Commit: `6347fdae3848cc43098d2f2e23e2f512546a1690`.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15386845652`).
- APK SHA-256: `ba2c2bf13c4e9acaf4d081cc8dfe409f41c88e43abce68e9827c63bea4648f33`.
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, Adreno runtime validation, and real downloaded-model inference.

## 2026-11-30 — atomic download reservation APK

- Actions [46433588940](https://github.com/deca19/LocalCanvas/actions/runs/46433588940): SUCCESS.
- Tests: 210 passed, 0 failures, 0 errors, 0 skipped; Lint PASS.
- ARM64 native build, JNI symbols, Vulkan linkage, APK ZIP integrity, and artifact upload: PASS.
- Commit: `67dd65c5fafce3ac0caa60c5333434e9a4d925cb`.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15387326815`).
- APK SHA-256: `1127a6093e7b50a37a875fa18e3ecd5df596d301fd9b51434c927a851a66e9a4`.
- Not performed: physical-device Vulkan/CPU fallback, thermal, battery, Adreno runtime validation, and real downloaded-model inference.

