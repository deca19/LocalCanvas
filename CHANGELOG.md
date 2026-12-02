# Changelog

## 2026-12-03 — CI hosted-runner timeout safeguards

- Added bounded setup/cache steps and documented the cancelled hosted-runner attempts without misreporting them as successful builds.

## 2026-12-03 — Backup checksum verification

- Added atomic SHA-256 sidecars for project/settings backups.
- Restore now rejects tampered backups while preserving compatibility with older backups without sidecars.

## 2026-12-03 — Persistent diagnostic report storage

- Diagnostic exports now persist under the app-private diagnostics directory before file sharing, preventing cache eviction from removing the shared report.
- Verified by Actions `46928554949`; CI APK artifact `15633621320`.

## 2026-12-03 — Atomic Gallery MediaStore export

- Made gallery image export atomic with `IS_PENDING` and failure cleanup.
- Verified in Actions `46926472358` with the ARM64 APK and Vulkan-linkage checks.

## 2026-12-03 — File-based diagnostic report sharing

- Diagnostic reports are now shared as actual sanitized text files through `FileProvider`.
- Verified in Actions `46923972444` with the ARM64 APK and Vulkan-linkage checks.

## 2026-12-03 — One-tap dependency installation and integrity revalidation

- Added sequential installation of required IP-Adapter, Depth, and OpenPose auxiliary models.
- Added format and SHA-256 revalidation before reusing an installed dependency.
- Verified in Actions `46921300622`; CI APK artifact `15631155120`.

## 2026-12-03 — JNI conditioning range validation

- Added native-boundary validation for ControlNet, IP-Adapter, and Img2Img strengths.
- Verified in Actions `46915179889` with the ARM64 APK and Vulkan-linkage checks.

## 2026-12-03 — Preserve multi-ControlNet strengths

- Fixed per-input multi-ControlNet strength loss during generation queue construction.
- Added persistence regression assertions for LoRA, ControlNet, and IP-Adapter weights.
- Verified in Actions `46912774000` with the ARM64 APK and Vulkan-linkage checks.

## 2026-12-03 — Installed model favorite filter

- Added a local model-store filter that shows only installed assets marked as favorites.
- Verified in Actions `46910426056` with the ARM64 APK and Vulkan-linkage checks.

## 2026-12-03 — Installed asset favorites

- Added persistent favorite toggles for installed model-store assets without changing activation or deletion behavior.
- Verified locally and in Actions `46907634881` with the ARM64 APK and Vulkan-linkage checks.

## 2026-12-02 — Model-store favorites

- Added persistent favorite toggles for online checkpoints and LoRA results.
- Verified the feature in Actions `46904081869` with a 212-test ARM64 APK build.

## 2026-12-02 — Model-store file selection

- Added version, exact file name, and size details to online model cards.
- Filtered online results by asset type before offering automatic installation.
- Added regression coverage for unsupported model file formats.
- Verified the change in Actions run `46901434140` with 212 passing tests and an ARM64 APK artifact.

## 2026-11-30 — Model integrity status APK

- Model-store cards now show whether the catalog SHA-256 is available for download verification.
- Actions build and ARM64 APK artifact verification passed in run `46435897631`.

## 2026-11-30 — Local regression verification

- Revalidated the current source with 105 unit tests, Lint, ARM64 native CMake, and debug APK packaging.
- Recorded the local APK SHA-256 in the development and test reports.

## 2026-11-30 — External LoRA trainer preflight

- Added validated `trainer_config.json` export for LoRA projects.
- Included the external trainer configuration in self-contained LoRA dataset ZIP packages.
- Explicitly mark the package as requiring an external trainer; Android-side LoRA training and checkpoint creation remain unimplemented.
- Added per-image SHA-256 values to the ZIP JSONL manifest for dataset integrity checks.

## 2026-11-30 — 생성 우선순위

- 생성 화면에 낮음·보통·높음 우선순위를 추가했다.
- 예약 시각에 도달한 대기 작업은 높은 우선순위부터 처리한다.
- 우선순위를 대기열 JSON에 저장하고 복원한다.

## 2026-11-30 — 생성 예약 대기열

- 생성 화면에 지연 시간 기반 예약 버튼을 추가했다.
- 예약 시각을 대기열 상태에 저장하고 복원한다.
- 예약 작업이 즉시 실행 가능한 작업을 막지 않도록 큐 선택 로직을 개선했다.
- 예약은 OS 알람이 아닌 앱 내부 생성 대기열 기능으로 명시했다.

## 2026-11-30 — GIF animation export

- Added standard GIF89a export from two or more selected gallery images.
- Added deterministic 3-3-2 palette quantization, LZW frame encoding, and atomic output replacement.
- Added a gallery action and explicit labeling that this is frame export, not AI video generation.
- Added `AnimatedGifEncoderTest` coverage.

## 2026-11-30 — verified model catalog

- Verified six public Hugging Face model URLs with HTTP HEAD requests.
- Replaced approximate IP-Adapter/CLIP Vision sizes with actual remote byte sizes.
- Added catalog SHA-256 values for post-download integrity checks.
- Added regression tests for catalog size and hash metadata.
- Local verification: 69 tests, Lint, ARM64 native build, and APK packaging passed.
- APK SHA-256: `5F131727A67E0BA042BC7251DBC8CC3B7D9F029D508ACC7B1FB09D1818D33BCA`.
- Actions run `46323329604` was cancelled after a stale SDK-installation runner; local verification remains authoritative.

## 2026-11-30 — Direct Conv engine option

- Added an explicit Direct Conv setting with a safe default of OFF.
- Connected the setting through queue persistence, Java JNI, C++ JNI, and `vae_conv_direct`.
- Added regression coverage for Direct Conv queue round-trip.
- Local verification passed: 68 tests, Lint, ARM64 native build, and APK packaging.
- APK SHA-256: `42D1276E30A739F136F3FB825C8E14D2EE61F3173532CBBE32165BD042B4B51F`.

## 2026-11-30 — V19.0 LoRA dataset checkpoint

- LoRA dataset picker now accepts image files and optional same-basename UTF-8 `.txt` sidecar captions.
- Sidecar captions are normalized and matched case-insensitively; `.txt` files are never decoded as images.
- Existing manual captions remain unchanged unless explicitly overwritten through the caption editor.
- Local verification: 68 unit tests, Lint, ARM64 native build, and APK packaging passed.
- Latest local APK SHA-256: `CE3F7D8B9A86284CB38640982ED03C4C2008517C15BA44F83943847AC51E72C6`.
- This is caption preparation only; AI autocaptioning and native LoRA training remain unimplemented.

## V15.4 (versionCode 154)

- 복구된 공식 Gradle Wrapper JAR 및 Wrapper 무결성 검사.
- 유효한 stable-diffusion.cpp 커밋 고정.
- LoRA를 `sd_opt_set_loras`로 실제 생성 옵션에 연결.
- 존재하지 않는 Canny C API 호출 제거 및 명시적 미지원 처리.
- `unitTests.returnDefaultValues` 제거.

## V15.3 (legacy)
- **엔진 API 명세 및 JNI LoRA 전달**: `ENGINE_API_COMPATIBILITY.md` 작성, `NativeEngine.nativeGenerateEx`·`GenerationQueue.Job`·`localcanvas_jni.cpp`에 `loraPaths`/`loraWeights` 인자 연결
- **리소스·데이터 보호**: `GenerationQueue` 작업 종료/취소 시 `tmp_*` 임시 이미지 자동 삭제, 캐릭터 선택 시 `fixedSeed` 및 `linkedLoraId` 자동 적용
- **테스트·빌드·문서 일관성**: `StorageAndStudioTest` 추가, 전체 소스 및 보고서 버전 `153` / `1.5.2-v15.3` 통일, `.github/workflows/build-apk.yml` 비순환 Gradle Wrapper 복구 검증 강화
## V16.0

- Bumped application version to 1.6.0 / code 160.
- Updated the CI workflow to build the current V16 source archive instead of the previous V15.4 archive.
- Fixed Hugging Face model-store results so repository pages are not offered as downloadable model files.
- Added direct-file discovery only for an unambiguous, large root-level checkpoint file; other repositories remain manual-import entries.
- Updated model-store and LoRA status text to distinguish connected code paths from unverified device-level results.

# V16.1 session updates

- Added a configurable Vulkan build flag while preserving Vulkan as the default.
- Verified the real stable-diffusion.cpp ARM64 CPU integration and produced an engine-included APK.
- Added reproducible development status and local-build evidence.

## 2026-11-29 — V19 integration checkpoint

- Added runtime Vulkan-generation failure invalidation and CPU-context retry.
- Added official DGL IP-Adapter + one-ControlNet composition with separate reference/control tensor inputs.
- Expanded Prompt Studio tags, user-defined tags, and favorites with persistent autocomplete ranking.
- Synchronized status, feature, test, and build reports to source checkpoint `91a88a9d0b24146a37d5146f864124863450b692`.

## 2026-11-29 — continuation checkpoint

- Added resumable LoRA downloads and normalized safe LoRA deletion paths.
- Prevented Depth ControlNet from using a luminance proxy when no real vision model is installed; added regression coverage.
- Added Gallery sorting by recent, oldest, name, and favorites.
- CI run `46251795515` passed with 42 tests, ARM64 native packaging, Vulkan compile/link checks, and APK SHA-256 `8525666DF3CA1F40B4085D3FBB551C09371A4A77E4F7640FB578E2B3C1828EC1`; the current local suite contains 43 tests.

## V19.0 continuation

- Added multi-reference IP-Adapter DGL graph and JNI Bitmap-array input.
- Added Android multi-select reference import and queue cleanup/restoration handling.
- Added regression coverage for independent named reference inputs.
- Final-head Actions build `46254353135` passed; CI APK SHA-256 `df4b87836e15946e3c2d597da9899a0ed9102ba06af8242a2d3532c9d1b5caae`.
- Added validated JSONL dataset manifest export for LoRA training projects; native LoRA optimization remains intentionally unimplemented.
- Added multi-ControlNet DGL/JNI graph inputs with independent model, hint, type, and strength application; queue integration remains pending.
- Actions `46256378458` passed for the multi-ControlNet source; APK SHA-256 `a441193c6cbf536c871bbd7f84e7413e0ee0d025d16a1da6ed0aa2af212f29e1`.
- Connected the multi-ControlNet DGL path to `GenerationQueue.Job` array fields while preserving the single-ControlNet native path.
- Final queue-wiring CI `46273290480` passed; APK SHA-256 `1816d889b6dc74c340976048ffae1051dbd371bc944b592893459d7653cba03d`.

## 2026-11-30 — local V19.0 verification checkpoint

- Character Studio reference, linked-LoRA, fixed-seed, and region bindings are persisted and covered by regression tests; semantic model conditioning remains unverified.
- Depth/OpenPose preprocessing remains explicitly unsupported without a bundled real vision runtime/model; luminance/edge proxies are not reported as AI preprocessing.
- Local command `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` passed with 63 tests and 0 failures/errors.
- APK: `app/build/outputs/apk/debug/app-debug.apk`; SHA-256 `BB2CDF193A82324A9AA522351E91ED5190788489DDE4ED99F759822EB26D2B63`.
- Static packaging checks passed: versionCode 161, target SDK 35, ARM64 AArch64 native ELF, required JNI symbols, and `libvulkan.so` dependency.
- Prerelease artifacts: `v19.0-local-20261130`; CI runner remained stuck and was cancelled, so no CI success or CI APK is claimed for this checkpoint.
- Physical-device Vulkan, CPU fallback runtime, Adreno, thermal, battery, and real-model inference validation remain excluded or unavailable.

## 2026-11-30 — prompt preset management

- Added explicit preset deletion with a confirmation dialog; deleting a preset does not remove prompt history or the tag catalog.
- Local verification after the change passed Java compilation, 63 unit tests, Lint, ARM64 CMake/native packaging, and APK assembly.
- New local APK SHA-256: `766E01E2848796BB99AE904251CCAE210C622C35563520E824AFB8B834958812`.
- Published prerelease `v19.0-local-20261130-preset` with this APK and source ZIP; source ZIP SHA-256 is `6D7384E55BE2F0961B479B10BADD8E43718639155F0A06C678F5E3949CD15D8B`.

## 2026-11-30 — gallery restore input preservation

- Generation jobs now retain original user-selected IP-Adapter and ControlNet input paths separately from temporary inference copies.
- Queue persistence and generated PNG metadata include these source paths, and gallery “설정 복사/재생성” restores them only when the files still exist.
- Added regression assertions for source-input persistence. Local verification passed with 63 tests, Lint, ARM64 native packaging, and APK assembly.
- New local APK SHA-256: `56941D49B420C95DF50E8244CEAC2440F2456322043ACB18D1FD5A2766ECB161`.

## 2026-11-30 — model duplicate protection

- Model import now compares candidate size and SHA-256 against installed files of the same asset type and rejects exact duplicates before atomic replacement.
- Added regression coverage for equal-content and different-content files.
- Local verification passed with 64 tests, Lint, ARM64 native packaging, and APK assembly.
- New local APK SHA-256: `F41B5453D5A4D015AD13EDEB21DDC5E7C683C6693A5A2111EA19B40248351E34`.
# 2026-11-30 — LoRA import safety

- LoRA import now uses the shared model write lease and rejects replacement while a queued generation is using the file.
- Imported LoRA files are validated and exact duplicates are rejected by size plus SHA-256 before atomic activation.
- Added regression coverage for hash-based duplicate detection.
- Verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` passed; 65 tests; ARM64 native build included.
- APK SHA-256: `8F30A6126C2BEE630E90CA90632F2B51825A4C0965DD649BC507437DD82CC7F5`.

# 2026-11-30 — LoRA sidecar captions

- Added deterministic UTF-8 sidecar caption import for LoRA datasets (`image.ext` → `image.txt`).
- Manual captions are preserved by default; overwrite is explicit.
- This is dataset tooling only and is not reported as AI auto-captioning.
- Verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` passed; 66 tests; ARM64 native build included.
- APK SHA-256: `29E2E876689C288C146FFCC82806CF784793A2EA0E2214F142A57DCDAF9FE69A`.

# 2026-11-30

- Added verified SD1.5 ControlNet model-store entries for Canny, Lineart, OpenPose, SoftEdge, and Scribble.
- Added catalog regression tests for exact file sizes and LFS SHA-256 values.
- Rebuilt and verified the debug APK locally; SHA-256 `C95A3A924B71691D683363991857A96E018028130CA4386C0E62F1B878676DF6`.
- Kept Depth/OpenPose preprocessing explicitly incomplete because no Android preprocessor runtime is bundled.

# 2026-11-30

- Prevented ControlNet type mismatch: Canny no longer silently substitutes for Lineart or another requested family.
- Added exact-family selector regression tests and rebuilt the APK.
- APK SHA-256: `6498C52798CEBB9BEFAEF9FE0CFE3234DBDDB129E15636730F2B38F415CE0F5F`.

# 2026-11-30

- GitHub Actions run `46327975852` successfully built and uploaded the latest ARM64 debug APK.
- CI APK SHA-256: `C00B4402EEA515896D5F227740127D5ADF4DFD6ABF1243A49117E29C4E2021C8`.

# 2026-11-30 — generation input validation

- Added pre-JNI validation for checkpoint, VAE, LoRA, ControlNet, IP-Adapter, encoder, edit source, mask, and reference files.
- Missing Img2Img/Inpaint inputs and mismatched multi-ControlNet arrays now fail explicitly instead of reaching native code with stale paths.
- Verification: 73 unit tests, Lint, ARM64 native build, and APK packaging passed.
- APK SHA-256: `8B39A9351DD14359D1B48CB402A8947078775AE9226CC81D8D8AADA690ACAAF1`.

# 2026-11-30 — pre-generation model integrity checks

- Added asynchronous `ModelManager.inspect()` checks for the selected checkpoint and auxiliary generation assets before queue submission.
- Corrupt, hash-mismatched, downloading, or dependency-incomplete files are rejected before JNI.
- Verification: 73 unit tests, Lint, ARM64 native build, and APK packaging passed.
- APK SHA-256: `F40B900DCB492FCA89CC50A22B80A18E42E34FAF6DA043E27A2AF650CE7CF589`.
- Actions `46352773162` was cancelled during SDK-cache restoration; local verification remains authoritative.

# 2026-11-30 — CI cache reliability

- Removed the full Android SDK cache restore that stalled multiple Actions runs.
- Kept Gradle caching through `actions/setup-java`; SDK components continue to install through the bounded official SDK manager step.
- Workflow success is pending a fresh Actions run.

# 2026-11-30 — CI cache reliability verified

- Actions `46353386562` succeeded after removing the stalled full Android SDK cache restore.
- CI APK SHA-256: `FC8099EDA95B6DB85C2DD5614B9ED4F3DC16E26BCBC467BAEF7F23E22BC4DC6F`.
- Artifact: `localcanvas-v16.1-native-arm64-debug` (`15347313715`).

# 2026-11-30 — IP-Adapter and LoRA native routing

- Routed single-reference IP-Adapter jobs with active LoRA through the native generation contract, where both `ip_adapter_image` and `loras` are assigned to the same engine options.
- Kept Hires.fix, Img2Img, and multi-reference restrictions explicit until their combined runtime paths are verified.
- Added regression coverage and verified the change in Actions `46424700469`.
- CI result: 204 tests passed, Lint/native/Vulkan/APK checks passed.
- APK SHA-256: `b3f6e128736b3cf23233d44e68cdca316a6f6e5107e9ef65fdb246afd78b526c`.

# 2026-11-30 — IP-Adapter + LoRA + ControlNet regression coverage

- Added a regression test for the single-reference IP-Adapter, LoRA, and ControlNet native routing combination.
- Actions `46426876470` verified 206 tests, Lint, ARM64/JNI/Vulkan checks, APK integrity, and artifact upload.
- APK SHA-256: `84bb09b6462bd31dacae2c8bc476558e1333a885b574d2e8e098be1796415982`.

# 2026-11-30 — model-store download integrity

- Preserved valid SHA-256 values from Hugging Face LFS metadata and Civitai file hashes.
- Passed those hashes into standard model and LoRA downloads for post-download verification.
- Added malformed-hash rejection tests.
- Actions `46429162181`: 210 tests passed; APK SHA-256 `09d6561a4ad126e8b9057a1b8f6f7e488ee9565c8bda1ab86aae3b17910c5891`.

# 2026-11-30 — native generation cleanup guard

- Guarded progress-callback cleanup when native context creation fails.
- Preserved the existing Vulkan generation failure → CPU retry path.
- Actions `46431332883`: 210 tests passed; APK SHA-256 `ba2c2bf13c4e9acaf4d081cc8dfe409f41c88e43abce68e9827c63bea4648f33`.

# 2026-11-30 — duplicate model download protection

- Replaced the download coordinator's check-then-put sequence with atomic `putIfAbsent` reservation.
- Concurrent UI events for the same model now share one active download instead of starting duplicates.
- Actions `46433588940`: 210 tests passed; APK SHA-256 `1127a6093e7b50a37a875fa18e3ecd5df596d301fd9b51434c927a851a66e9a4`.

