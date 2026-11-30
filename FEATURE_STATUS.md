# LocalCanvas V19.0 기능 구현 현황표

## 2026-11-30 실제 토크나이저 API 감사

- 고정 stable-diffusion.cpp 소스의 토크나이저는 `conditioner.hpp` 내부 구현이며 Android JNI용 공개 토큰 카운트 C API는 확인되지 않았다.
- 앱은 현재 UI에 `추정 태그 토큰`으로 표시하며 모델 토큰 수라고 가장하지 않는다.
- 상태: `UNSUPPORTED / HONEST LIMITATION`; 공개 엔진 API가 추가되면 모델별 실제 토크나이저 연결 대상으로 남긴다.

## 2026-11-30 LoRA architecture selection

- LoRA Studio now persists the selected base architecture (for example SD 1.5 or SDXL) into the training project and external trainer configuration.
- 상태: `PARTIAL / BUILD VERIFIED` 예정. 실제 외부 트레이너 실행과 네이티브 LoRA 학습은 미구현이다.

## 2026-11-30 Actions 46409972995 checkpoint

- LoRA 외부 학습 설정, ZIP·standalone 매니페스트 이미지 SHA-256 기록 및 관련 테스트가 원격 빌드에서 검증됐다.
- Actions의 실제 APK·ARM64 ELF·JNI·Vulkan 링크 검증은 성공했다.
- 실제 LoRA 학습과 실모델 추론은 여전히 `PARTIAL`이며 완료로 표시하지 않는다.

## 2026-11-30 LoRA 외부 학습 설정 checkpoint (latest)

- LoRA Studio 학습 프로젝트가 검증된 데이터셋에 대해 `trainer_config.json`을 원자적으로 내보낸다.
- ZIP 패키지에도 `trainer_config.json`을 포함해 Rank, Steps, Learning Rate, 매니페스트·이미지 경로를 외부 트레이너가 읽을 수 있게 했다.
- `requiresExternalTrainer=true`, `trainingPerformedByApp=false`를 명시한다. 앱 내부 LoRA 학습이나 `.safetensors` 생성으로 표시하지 않는다.
- 상태: `PARTIAL / BUILD VERIFIED`. 외부 트레이너 실행, 자동 캡셔닝, 네이티브 모바일 학습은 미구현이다.
- ZIP `metadata.jsonl`에는 각 이미지의 SHA-256도 포함해 외부 학습 전에 데이터 손상을 확인할 수 있다.

## 2026-11-30 생성 우선순위

- `IMPLEMENTED / LOCAL BUILD VERIFIED` — 생성 작업에 낮음·보통·높음 우선순위를 지정하고, 실행 가능한 작업 중 높은 우선순위를 먼저 처리한다.
- 우선순위는 대기열 저장·복원에 포함된다.

## 2026-11-30 생성 예약

- `IMPLEMENTED / LOCAL BUILD VERIFIED` — 생성 화면에서 지연 시간을 지정하고, 예약 시각을 대기열 JSON에 저장한다.
- 예약 전 작업은 실행되지 않으며, 즉시 실행 가능한 작업을 우선 처리한다.
- 백그라운드 OS 알람 및 실기기 절전 동작은 별도 검증 대상이다.

## 2026-11-30 GIF 내보내기

- `IMPLEMENTED / LOCAL BUILD VERIFIED` — 갤러리에서 두 장 이상 선택한 이미지를 표준 GIF 애니메이션으로 저장한다.
- 일반 프레임 합성이며 text-to-video, image-to-video, 영상 참조, 오디오 생성, 음성 생성 기능으로 표시하지 않는다.
- `AnimatedGifEncoderTest`가 GIF 헤더, 다중 프레임 블록, 팔레트 양자화, 종료 바이트를 검증한다.

## 2026-11-30 ControlNet/IP-Adapter 복원 상태 guard APK

- 소스 `f4f6eebdd086b0817bd9258d685234cad7f4d656`에서 고아 ControlNet 메타데이터와 IP-Adapter 참조 이미지/강도 배열 불일치를 JNI 이전에 거부한다.
- Actions `46391772372` 성공, APK SHA-256: `B53D3416E333BBD2F093F1EB9CD4EF27F7DC3D8F0D2774BB13CFF2B18802CA11`.
- 상태: `PARTIAL / BUILD VERIFIED`. ARM64 패키징과 검증 로직은 확인했지만 실제 모델 추론은 검증하지 않았다.

## 2026-11-30 LoRA array-state guard APK

- 소스 `3886e4f9eec4220e08568dc75a831c18cf18e5ed`에서 복원된 작업의 LoRA 경로 배열과 강도 배열이 한쪽만 null인 손상 상태를 JNI 호출 전에 거부한다.
- Actions `46390112088` 성공, APK SHA-256: `0122EEE9AF50958DFC9055B00F382F2F6A4C1A8A2CCB059BF75D03F503965F63`.
- 상태: `PARTIAL / BUILD VERIFIED`. ARM64 네이티브 라이브러리 패키징은 확인했지만 실제 LoRA 모델 추론은 검증하지 않았다.

## 2026-11-30 LoRA 메타데이터 회귀 테스트 APK

- 소스 `082abf48231917e471f0b7b79ae932bc824d6109`에서 모델·LoRA 아키텍처 저장/복원 회귀 테스트를 추가했다.
- Actions `46388007371` 성공, APK SHA-256: `FFE422EAFDCF8D5D883BD26DE0EF2B7FA48077A8809FCA6863147A51F50AFE38`.
- 상태: `PARTIAL / BUILD VERIFIED`. 실제 LoRA 추론 및 모바일 학습은 여전히 미검증/미구현이다.

## 2026-11-30 LoRA 복원 큐 호환성 체크포인트

- 소스 `9c094d3cd49c8fdc99dd43e186e07f16d9515b58`에서 큐 작업에 LoRA 아키텍처를 저장하고 복원 후 호환성을 검사한다.
- Actions `46385676435` 성공, APK SHA-256: `B3A3CC43DA23C40CAEA3D1EE4625624531C15D2FC453C20D75C940F78CCE7CBB`.
- 상태: `PARTIAL / BUILD VERIFIED`. 실제 LoRA 모델 로딩·이미지 추론과 LoRA 학습은 아직 검증 또는 구현되지 않았다.

## 2026-11-30 LoRA pre-JNI structure validation checkpoint

- Active LoRA files now pass `DownloadValidator.isSupportedModel()` immediately before queue submission, off the UI thread.
- Actions `46383644166` succeeded; APK SHA-256: `85AD30F7BC5BC656525F4C733DF17F8B2F4D8B9A57AB9DA6DE1D3D138A8D15AC`.
- Status remains `PARTIAL / BUILD VERIFIED`: actual LoRA inference, mobile training, and `.safetensors` creation remain pending.

## 2026-11-30 AI upscaler integrity checkpoint

- Native ESRGAN upscaling now checks the selected installed asset with `ModelManager.inspect()` immediately before execution and rejects null results.
- Actions `46381961561` succeeded; APK SHA-256: `CDC7AE4FE3D3E64B4E6E7F076A6D39583F754EA505CAFFFD846E1901F45D0B3C`.
- Status remains `PARTIAL / BUILD VERIFIED`: actual upscaler model runtime and image-quality verification remain pending.

## 2026-11-30 ControlNet vision preprocessor wiring checkpoint

- Single and multi-ControlNet Depth/OpenPose paths now resolve the installed `midas-depth-small` or `openpose-lite` asset, run integrity inspection, and pass it to `DepthPreprocessor`/`PosePreprocessor`.
- Actions `46380021858` succeeded; APK SHA-256: `13D002552FECF8BD1111449DB925A92C1C6BC25EE03A3265B3E729DCB3C8571C`.
- Status remains `PARTIAL / BUILD VERIFIED`: actual device/model inference and full OpenPose parity are still unverified.

## 2026-11-30 IP-Adapter ControlNet sampler fix checkpoint

- Corrected the single IP-Adapter + ControlNet DGL graph's sampler/scheduler literals.
- Actions `46371744376` succeeded; APK SHA-256: `B25CE9B1DB7328D10812805B3DC5302901FF5F7902F5CD5E564E59E49B5BB66B`.
- This removes a graph validation failure risk but does not claim real-model inference.

## 2026-11-30 DGL CPU RNG execution checkpoint

- Host workflow `46370246110` passed the CPU RNG and `tensor::randn_like` execution check.
- The Android DGL graph RNG path is now backed by an engine-verified portable algorithm rather than a CUDA-only selector.

## 2026-11-30 portable DGL RNG APK checkpoint

- Source `e764b84d29c0e766fb8cc93a7af3df52be1c2860` built successfully in Actions `46368927844`.
- APK SHA-256: `810E63B8353A5C3337527A24907D705349508728EEA79D528FB5F1FB5727434C`.
- The change removes CUDA-only RNG selection from Android DGL graphs; actual model inference remains unverified.

## 2026-11-30 DGL host execution checkpoint

- Ubuntu Actions `46368190849` successfully built the pinned stable-diffusion.cpp CPU library and ran `sd_dgl_check` plus `sd_dgl_run` tensor verification.
- DGL input/output API behavior is now host-verified. Real model execution and device inference remain separate pending items.
- DGL image graph RNG selection was changed from CUDA-only to portable CPU RNG; related graph regression tests pass.

## 2026-11-30 corrected remote APK and gap audit

- Corrected source head `a79fcea40745ad71e07ce43ba6c8e0647cdc2ea0` produced a successful Actions build `46366612514`.
- APK SHA-256: `820C274719138BADC8EE84711A41FF226452238524507289B9177B261E116EB6`.
- `V19_IMPLEMENTATION_GAPS.md` records the remaining model-runtime and training limitations without marking scaffolding as completed inference.

## 2026-11-30 IP-Adapter + multi-ControlNet composition checkpoint

- Added an actual combined DGL/JNI input path for independently named IP-Adapter reference images and multiple ControlNet hint images.
- The queue no longer rejects this combination solely because both features are enabled; it still rejects unsupported LoRA, Hires.fix, and Img2Img combinations.
- Added graph source regression coverage. Local verification: 78 tests, Lint, ARM64 native build, and APK packaging passed.
- This is source/ABI verification only; real-model DGL execution and physical-device inference remain unverified.

## 2026-11-30 preprocessor import checkpoint

- Model Store now exposes a dedicated `Depth/Pose 전처리` local-import action.
- Imported ONNX and TFLite preprocessors keep their source suffix and are structurally validated before installation.
- Local verification passed: unit tests, Lint, ARM64 native build, and APK packaging; APK SHA-256 `1EC5C3ACD574C014CEB2E8894F8A7295FAAD64B227A14987C880535728F5060A`.

## 2026-11-30 preprocessor format fix

- `ModelManager` now preserves a catalog preprocessor's concrete file suffix: MiDaS is stored as `.onnx` and Lightweight OpenPose as `.tflite`.
- Listing, duplicate detection, import/download validation, and removal now recognize both preprocessor formats.
- Online store asset mapping now also understands IP-Adapter and image-encoder entries when a verified direct file is returned; unsupported kinds remain manual-import only.
- Verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` passed locally; APK SHA-256 `C96C8BD2E1B3038A6EA2256098F68234DA9620B41DA83465AC8344602240D0A2`.
- This does not claim Android device inference, IP-Adapter runtime inference, or full OpenPose parity.

## 2026-11-30 latest CI checkpoint

- Remote branch head: `526a1d1c808c7a78cae38616994dd1beb5b822a5`.
- Latest APK workflow is running at [Actions 46359396568](https://github.com/deca19/LocalCanvas/actions/runs/46359396568); no remote success is claimed until its terminal result and artifact are inspected.
- DGL host smoke workflow is running at [Actions 46359253341](https://github.com/deca19/LocalCanvas/actions/runs/46359253341); no `sd_dgl_run` success is claimed until its log completes.

## 2026-11-30 Depth ControlNet catalog checkpoint

- Added the verified SD1.5 Depth ControlNet checkpoint to the one-touch model catalog.
- URL: `https://huggingface.co/lllyasviel/control_v11f1p_sd15_depth/resolve/main/diffusion_pytorch_model.fp16.safetensors`.
- Verified by HTTP HEAD `200 OK`, `722,598,642` bytes, and ETag/LFS SHA-256 `dc7050b6b43d09158d076a3fefd0c8334aa94dabec009260850ad0bda31bdd69`.
- Historical checkpoint: the catalog entry was initially installable before the MiDaS runtime was bundled. The current source includes the ONNX Runtime/MiDaS CPU preprocessor; missing or integrity-failing preprocessor files are still rejected explicitly.
- Regression coverage: `ModelStatusTest.catalogIncludesVerifiedSd15ControlNetFiles`.

## 2026-11-30 Depth preprocessing runtime checkpoint

- Added `onnxruntime-android:1.20.0` and `DepthPreprocessor`, which performs real MiDaS v2.1 Small ONNX CPU inference with NCHW normalization and returns a resized depth map for ControlNet.
- Added ONNX ModelProto graph validation and a verified `midas-depth-small` preprocessor catalog entry.
- Depth status is now `IMPLEMENTED / COMPILE VERIFIED / DEVICE RUNTIME PENDING`; the app blocks the feature when the preprocessor is absent or fails integrity inspection.
- OpenPose now has a compile-verified lightweight TFLite path using the public Apache-2.0 `pose_256_fp16.tflite` model (256px, 18 body keypoints, CPU interpreter). It is limited to a single body skeleton; multi-person, hands, and face landmarks are not implemented. Device runtime remains pending.

## 2026-11-30 OpenPose TFLite checkpoint

- Added the verified `openpose-lite` preprocessor catalog item: 8,339,040 bytes, SHA-256 `669e786bbc8add5f9153747d0d122a0468d86391b38813401e0bb2203210bb7d`.
- Added TensorFlow Lite Android runtime, bounded `TFL3` file validation, 256px NHWC normalization, heatmap argmax post-processing, and a 18-keypoint skeleton preview path.
- Status: `IMPLEMENTED / COMPILE VERIFIED / DEVICE RUNTIME PENDING`; this is not a claim of full OpenPose parity or multi-person pose support.

- 최신 커밋 `45014a8f0ecba25c52a78058844d8112beb6e430`의 GitHub Actions `46327975852`가 성공했다.
- CI에서 Java/리소스/C++/JNI, 테스트, Lint, ARM64 ELF, Vulkan 링크, APK 업로드 검증이 완료됐다.
- CI APK SHA-256: `C00B4402EEA515896D5F227740127D5ADF4DFD6ABF1243A49117E29C4E2021C8`.
- [Actions 실행](https://github.com/deca19/LocalCanvas/actions/runs/46327975852)

## 2026-11-30 ControlNet type selection checkpoint

- ControlNet 모델 선택기가 요청 유형과 다른 체크포인트를 대체 선택하지 않도록 수정했다. Lineart 요청은 Canny를 자동 대체하지 않으며, 정확한 모델이 없으면 선택 실패로 처리한다.
- 로컬 검증: 71개 단위 테스트, 실패 0, 오류 0, Lint, ARM64 native build, APK packaging 통과.
- APK SHA-256: `6498C52798CEBB9BEFAEF9FE0CFE3234DBDDB129E15636730F2B38F415CE0F5F`.

## 2026-11-30 ControlNet catalog checkpoint

- 실제 공개 Hugging Face 파일을 확인한 SD1.5 ControlNet fp16 모델 5종을 원터치 설치 카탈로그에 추가했다: Canny, Lineart, OpenPose, SoftEdge, Scribble.
- 각 항목은 HTTPS URL, 722,598,642바이트 예상 크기, LFS SHA-256을 사용하며 다운로드 완료 후 기존 무결성 검사를 거친다.
- OpenPose 모델 파일은 카탈로그에 있지만 전처리 런타임은 별도이므로 모델 파일 설치만으로 OpenPose 생성을 완료로 표시하지 않는다.
- 로컬 검증: `:app:testDebugUnitTest` 70개 통과, `:app:lintDebug`, `:app:assembleDebug` 및 ARM64 native build 통과.
- APK SHA-256: `C95A3A924B71691D683363991857A96E018028130CA4386C0E62F1B878676DF6`.

## 2026-11-30 verified model catalog checkpoint

- Hugging Face 공개 모델 URL 6개에 대해 HEAD 응답이 `200 OK`임을 확인했다.
- SD1.5, SDXL, SD1.5 VAE, SDXL fp16-fix VAE, IP-Adapter, CLIP Vision 파일의 실제 크기와 SHA-256을 카탈로그에 반영했다.
- IP-Adapter 파일은 약 42.6 MiB, CLIP Vision H/14 파일은 약 2.53 GB이며, 추정값을 실제 크기로 수정했다.
- 모델 다운로드 완료 후 카탈로그 SHA-256 불일치가 자동으로 `HASH_MISMATCH`로 판정된다.
- 로컬 검증: 69개 단위 테스트, Lint, ARM64 CMake/native build, APK packaging 통과.
- APK SHA-256: `5F131727A67E0BA042BC7251DBC8CC3B7D9F029D508ACC7B1FB09D1818D33BCA`.

## 2026-11-30 Direct Conv engine checkpoint (latest)

- Direct Conv 옵션을 설정 UI에서 명시적으로 켤 수 있도록 추가했으며 기본값은 `OFF`이다.
- `GenerationQueue.Job` JSON 저장·복원, Java JNI 선언, C++ JNI 구현, `vae_conv_direct` stable-diffusion.cpp 옵션까지 연결했다.
- Vulkan CPU 폴백 컨텍스트는 안전성을 위해 Direct Conv를 자동으로 켜지 않는다.
- 로컬 검증: 68개 단위 테스트, Lint, ARM64 CMake/native build, APK packaging 통과.
- APK SHA-256: `42D1276E30A739F136F3FB825C8E14D2EE61F3173532CBBE32165BD042B4B51F`.

> Direct Conv의 실제 GPU 안정성·속도는 실기기 검증 범위에서 제외한다.

## 2026-11-30 LoRA sidecar caption checkpoint (latest)

- 데이터셋 선택기에서 이미지와 같은 이름의 UTF-8 `.txt` 캡션을 함께 선택하고 자동 매칭하는 기능 추가.
- `.txt` 파일은 이미지로 저장하지 않으며, 캡션 줄바꿈은 공백으로 정규화한다.
- 기존 수동 캡션은 기본적으로 유지하며, 명시적 overwrite에서만 교체.
- AI 자동 캡셔닝이나 네이티브 LoRA 학습으로 표시하지 않음.
- 로컬 검증: 68개 단위 테스트, Lint, ARM64 CMake/native build, APK packaging 통과.
- 최신 로컬 커밋: `c7e0f118f1954d30e3e253cb160350121432ee57`.
- APK SHA-256: `CE3F7D8B9A86284CB38640982ED03C4C2008517C15BA44F83943847AC51E72C6`.

## 2026-11-30 LoRA import safety checkpoint

- LoRA 가져오기는 모델 쓰기 잠금을 사용하고, 생성 대기열에서 사용 중인 파일의 교체를 차단한다.
- SafeTensors/GGUF 형식 검증 후 크기와 SHA-256이 모두 같은 중복 파일을 원자 교체 전에 거부한다.
- `LoraCompatibilityTest`에 동일 파일·다른 파일 해시 비교 회귀 테스트를 추가했다.
- 로컬 검증: 65 tests, Lint, ARM64 CMake/native build, APK packaging 통과.
- APK SHA-256: `8F30A6126C2BEE630E90CA90632F2B51825A4C0965DD649BC507437DD82CC7F5`.

> 최신 소스 기준. 실기기/GPU 런타임과 실제 모델 추론은 별도로 표시하며 완료로 표시하지 않는다.

## 2026-11-30 latest verified checkpoint

- Source: local `77797cc`; remote `745fca4817c85d6098a827bb403a40148e576b0a`.
- Verification: 64 unit tests, Lint, Java/resource compilation, ARM64 CMake/native build, and APK packaging passed locally.
- Model import/export now includes exact-duplicate rejection using file size plus SHA-256 before atomic replacement.
- Gallery settings restore now records original IP-Adapter and ControlNet source inputs separately from temporary generation copies and restores only existing files.
- APK SHA-256: `F41B5453D5A4D015AD13EDEB21DDC5E7C683C6693A5A2111EA19B40248351E34`.
- CI note: latest external Actions runners were cancelled before a successful build result; local verification is authoritative for this checkpoint.

## 2026-11-30 queue input validation checkpoint

- GenerationQueue now validates all file-backed generation inputs before JNI, including edit source/mask, LoRA, VAE, ControlNet, IP-Adapter, encoder, and multi-input array cardinality.
- This prevents stale temporary files from being passed to native code and prevents a missing Img2Img source from being treated as a txt2img request.
- Status: `IMPLEMENTED / BUILD VERIFIED` — `GenerationQueue.java`, `GenerationQueueTest.java`.
- Local verification: 73 tests, Lint, ARM64 native build, and APK packaging passed.
- Real model loading and physical-device inference remain unverified.

## 2026-11-30 pre-generation model integrity checkpoint

- Generation setup performs asynchronous `ModelManager.inspect()` checks for selected model dependencies before creating a queue job.
- Status: `IMPLEMENTED / BUILD VERIFIED` — `V14Activity.java`.
- Corrupt, hash-mismatched, downloading, or dependency-incomplete assets are blocked before JNI.
- Local APK SHA-256: `F40B900DCB492FCA89CC50A22B80A18E42E34FAF6DA043E27A2AF650CE7CF589`.
- Actions `46352773162` was cancelled during SDK-cache restoration; no CI APK is claimed for this checkpoint.

## 2026-11-30 CI cache reliability verification

- Actions `46353386562` passed after removing the stalled full Android SDK cache restore.
- Gradle cache remained enabled through `setup-java`; official SDK/NDK/CMake installation and Vulkan tool checks passed.
- CI verified the ARM64 APK, native JNI symbols, Vulkan linkage, tests, Lint, and SHA-256.
- CI APK SHA-256: `FC8099EDA95B6DB85C2DD5614B9ED4F3DC16E26BCBC467BAEF7F23E22BC4DC6F`.

| 영역 | 세부 기능 | 상태 | 근거 파일 | 비고 |
|---|---|---|---|---|
| 1. 엔진 | stable-diffusion.cpp C API, Vulkan/CPU 폴백, Txt2Img, 취소, 언로드 | `COMPILE VERIFIED` | `localcanvas_jni.cpp`, `NativeEngine.java`, `ENGINE_API_COMPATIBILITY.md` | CI Vulkan 검사 PASS; 실기기 추론 `BLOCKED` |
| 1. 엔진 | LoRA 네이티브 전달 (`jLoraPaths`/`jLoraWeights` JNI 연결 + `lora_apply_mode=at_runtime`) 및 IP-Adapter DGL 그래프의 sampler/scheduler 전달 | `PARTIAL / BUILD VERIFIED` | `localcanvas_jni.cpp`, `GenerationQueue.java`, `DglIpAdapterGraph.java` | JNI/Java wiring and graph source validation verified; device/model runtime still pending |
| 2. 생성 설정 | Prompt/Negative, Seed, Steps, CFG, 해상도/비율, Batch, Sampler, Scheduler, CLIP Skip, Hires.fix, VAE | `IMPLEMENTED` | `V14Activity.java`, `GenerationQueue.java` | 실기기 검증 `BLOCKED` |
| 3. LoRA | import/ON-OFF/강도/카테고리/트리거/캐릭터 연결, 기본 모델 아키텍처 호환성 차단, 검증 HTTPS 다운로드, 중단 후 Range/ETag·Last-Modified 재개, 학습 프로젝트·다중 이미지 데이터셋·기본 캡션·Rank/Steps/LR 설정 저장·검증, JSONL 매니페스트 및 self-contained ZIP 패키지 내보내기, JNI 배열·강도 경계 검증 | `PARTIAL / BUILD VERIFIED` | `LoraManager.java`, `LoraTrainingProject.java`, `LoraTrainingProjectTest.java`, `LoraCompatibilityTest.java`, `localcanvas_jni.cpp`, `V14Activity.java` | 실제 자동 캡셔닝·네이티브 학습 엔진·결과 `.safetensors` 생성과 실모델 추론은 미연결 |
| 4. 편집 | Img2Img, Inpaint(`MaskCanvasView`), 멀티터치 확대·이동, 마스크 Undo/Redo, 이미지 변환·Director 미리보기 Undo/Redo, Outpaint, 회전/자르기/크기 조절, CPU Canny/Lineart/Scribble/SoftEdge/Sketch/Color-grade/Grayscale/Invert/Sharpen/Denoise/Palette/연결 배경 제거, 처리 결과 PNG 저장, ESRGAN AI 업스케일 vs Bicubic 분리, 전/후 비교, MiDaS ONNX Depth·lightweight OpenPose TFLite 전처리 | `PARTIAL / BUILD VERIFIED` | `MaskCanvasView.java`, `BitmapHistory.java`, `MaskCoordinateTransform.java`, `ImageEditProcessor.java`, `DepthPreprocessor.java`, `PosePreprocessor.java`, `V14Activity.java` | 크기 조절은 일반 bicubic 변환이며 AI 업스케일과 구분; 배경 제거는 경계 색상 기반 CPU 편집 유틸리티이며 AI 세그멘테이션으로 표시하지 않음; Depth/OpenPose는 실제 모델·실기기 추론이 미검증이며 OpenPose는 단일 18-keypoint body 범위 |
| 5. 스토어 | HuggingFace & Civitai(SFW `nsfw=false`) 검색, 버전별/파일별 직접 다운로드 항목, 로컬 import/export, 구조·SHA·의존성 상태 구분 | `IMPLEMENTED / BUILD VERIFIED` | `ModelStoreRepository.java`, `ModelManager.java`, `V14Activity.java` | 실제 모델 추론 `INFERENCE_PENDING`; export는 읽기 잠금과 바이트 검증 후 사용자 문서로 복사 |
| 6. 다운로드 | HTTP 200/206/416, URL+ETag/Last-Modified 바인딩, 재시도 상한(3회), 속도/ETA, SHA-256, GGUF/SafeTensors 전체 구조 파서, 원자 교체 | `IMPLEMENTED / UNIT VERIFIED` | `ModelManager.java`, `DownloadValidator.java`, `AtomicModelFile.java`, `DownloadCoordinator.java` | HTTP 통합 시나리오 포함 |
| 7. 모델 관리 | `ModelLeaseManager` 읽기/쓰기 락, ON/OFF, RAM/공간 확인 | `IMPLEMENTED` | `ModelLeaseManager.java`, `ModelManager.java` | - |
| 8. 프롬프트 스튜디오 | 400개 이상 중복 없는 오프라인 태그 DB, 한글→영어 태그, 중복/충돌 감지, 가중치, 프리셋, 기록, 랜덤 태그, 프롬프트 혼합, 입력 중 실시간 추정 토큰 수 | `IMPLEMENTED / BUILD VERIFIED` | `PromptStudio.java`, `PromptStudioCatalogTest.java`, `V14Activity.java` | 모델별 실제 토크나이저 수는 미연결 |
| 9. 캐릭터 스튜디오 | 프로필, 외형·의상·표정·포즈, 행동·대상 캐릭터, 정규화 영역, LoRA/고정 Seed, 참조 이미지, 복제, 조합, JSON 백업 | `PARTIAL / BUILD VERIFIED` | `CharacterStudio.java`, `V14Activity.java` | 실제 독립 영역 생성 엔진은 미연결 |
| 10. 프로젝트/웹툰 | 스토리보드, 장면 생성/편집/순서/복제/삭제, 컷별 네거티브·모델·캐릭터 재사용 설정, 외부 이미지 가져오기, 컷 이미지 X/Y/배율 배치, 드래그·핀치 패널 미리보기, 말풍선 대사·위치·글자 크기, 효과음, 전체 장면 순차 생성 대기열, 세로 PNG 내보내기, PNG/JPEG 분할 내보내기, 전체 프로젝트 ZIP 백업·복원, 진행률·취소, 높이 제한 | `PARTIAL / BUILD VERIFIED` | `ProjectManager.java`, `WebtoonPanelLayoutView.java`, `GenerationQueue.java`, `V14Activity.java` | 장면 ID 기반 결과 매핑과 순차 대기열은 구현; ZIP 복원은 storyboard JSON 필수, 경로 탈출·항목 수·압축 해제 크기 검사를 통과한 새 프로젝트로 원자 이동; 캐릭터 영역 생성과 엔진 수준의 장면 일관성은 아직 미연결 |
| 11. 대기열 | 단일 소비자, 일시정지/순서/취소, 실패·취소 작업 재시도, 전체 생성 설정 디스크 영속화·복원, 유휴 상태 즉시 복원, ForegroundService 알림, 임시 파일 정리 | `IMPLEMENTED / BUILD VERIFIED` | `GenerationQueue.java`, `GenerationForegroundService.java`, `GenerationQueueTest.java` | 실행 중/대기 중 작업이 있으면 덮어쓰지 않고 다음 앱 시작에 적용 |
| 12. 갤러리 | 비동기 메모리·디스크 썸네일 캐시, 페이지네이션, 검색/즐겨찾기/태그, 폴더 분류·필터, PNG `tEXt` 메타데이터, 프롬프트·샘플러·LoRA·단일·다중 ControlNet·IP-Adapter 설정 복원, 2장 이미지 비교, 메타데이터 차이, 다중 선택·일괄 MediaStore 저장, 공유 | `IMPLEMENTED / BUILD VERIFIED` | `GalleryRepository.java`, `ImageEditProcessor.java`, `V14Activity.java` | 다중 ControlNet은 모델/입력/유형/강도를 저장하며 입력 파일이 없으면 활성화하지 않음; 파생 썸네일은 앱 캐시에 저장되고 원본 파일 변경 시 키가 바뀜; 폴더와 선택 상태는 앱 메타데이터로 저장되며 원본 PNG는 이동하지 않음; 설치되지 않은 모델·참조 파일은 복원하지 않음 |
| 12. 생성 비교 | Steps × CFG × Seed × Sampler × Scheduler Cartesian 축 검증, 최대 32개 작업 제한, 기존 생성 큐에 개별 작업 등록 | `IMPLEMENTED / BUILD VERIFIED` | `GenerationComparisonPlan.java`, `V14Activity.java`, `GenerationComparisonPlanTest.java` | LoRA/ControlNet 등 다른 축은 현재 UI에서 고정; 결과 이미지는 엔진과 모델에 의존 |
| 12. ControlNet 구성 | 생성 화면의 단일·다중 유형/참조 이미지/강도, Canny/Lineart/SoftEdge/Scribble/Tile 전처리, 여러 ControlNet 항목의 enable/type/model/preprocessor/input/strength/guidance start/end/resolution JSON 저장·복원, 다중 DGL 모델·힌트 그래프, JNI Bitmap 배열 입력, GenerationQueue 다중 배열 경로 | `PARTIAL / BUILD VERIFIED` | `ImageEditProcessor.java`, `ControlNetBindingSet.java`, `DglIpAdapterGraph.java`, `GenerationQueue.java`, `NativeEngine.java`, `localcanvas_jni.cpp`, `V14Activity.java` | 생성 화면에서 2~8개 입력이 다중 DGL 큐로 연결됨; 일반 생성 JNI ABI는 한 ControlNet이며 다중 DGL 실모델 추론과 Depth/OpenPose 전처리는 미검증 |
| 13. Reference Studio | 캐릭터/스타일/의상/구도/색감 역할 선택, 전체·이미지별 IP-Adapter 참조 강도 조절·저장·복원, 파일 메타데이터 저장, 이미지별 weight/fidelity/preferSameOutfit, 최대 16장 프리셋 JSON 저장·복원, 다중 이미지 DGL 입력 경로, 다중 참조별 강도 큐·JSON·DGL 전달 | `PARTIAL / BUILD VERIFIED` | `ReferenceConfig.java`, `ReferenceImageStore.java`, `DglIpAdapterGraph.java`, `GenerationQueue.java`, `NativeEngine.java`, `V14Activity.java` | 이미지별 강도 UI와 전달 계약은 구현됐지만 역할별 독립 의미 적용과 실제 다중 참조 모델 추론은 실모델·실기기 없이 미검증; 단일 참조+LoRA는 네이티브 계약으로 전달, Hires/Img2Img와 다중 참조 조합은 여전히 제한 |
| 13. UI | Edge-to-Edge `WindowInsets`, 다크/라이트 테마, 반응형 레이아웃, 접근성 | `IMPLEMENTED` | `UiKit.java`, `V14Activity.java` | - |
| 14. 성능/발열 | Vulkan+CPU 폴백, Thermal API(API 29+), 배터리/RAM 조절 | `IMPLEMENTED` | `PerformanceMonitor.java` | Adreno 840 실측 `BLOCKED` |
| 15. 저장공간 | 카테고리 용량, 캐시/임시파일 정리, 중복 SHA-256, JSON 백업/복원, 갤러리 메타데이터·생성 대기열 백업, v14→v15 마이그레이션 | `IMPLEMENTED / BUILD VERIFIED` | `StorageCenter.java` | 대기열 복원은 다음 앱 시작에서 적용 |
| 16. 진단 | 링 버퍼 로그, 오류 안내, 개인정보 제외 리포트 저장·Android 공유 | `IMPLEMENTED / BUILD VERIFIED` | `DiagnosticsCenter.java`, `V14Activity.java` | 공유는 저장된 리포트 내용을 기본 Android 공유 시트로 전달 |
| CI / APK | GitHub Actions V16.1 `46129902303` (`lint test assembleDebug` + ARM64/JNI/Vulkan 검사) | `PASS` | `.github/workflows/build-apk.yml` | [실행 기록](https://github.com/deca19/LocalCanvas/actions/runs/46129902303) |

## 2026-11-29 latest source checkpoint

- LoRA downloads now preserve a `.part` payload and validator metadata when cancelled, resume with HTTP Range/If-Range, restart safely when a server ignores Range, and verify size/hash/format before atomic activation.

- Source checkpoint: `91a88a9d0b24146a37d5146f864124863450b692` on `fix/v16.1-core`.
- Local verification: `:app:testDebugUnitTest` (41 tests), `:app:assembleDebug`, ARM64 CMake/native build: PASS.
- The JNI generation path now retries a failed Vulkan `sd_generate_image` operation on a newly created CPU context when CPU fallback is enabled. This is compile-verified only; physical runtime fallback remains intentionally unverified.
- IP-Adapter DGL now has a real combined IP-Adapter + one-ControlNet path using two named tensor inputs and official `ip_adapter::apply` / `controlnet::apply` operations. The ABI still represents one ControlNet per job; multi-ControlNet simultaneous application remains `PARTIAL`.
- Prompt Studio now persists custom tags and favorites and ranks them in cursor autocomplete; the token count remains explicitly approximate until a model-specific tokenizer contract is exposed.
- Latest local APK SHA-256: `ACE2B7E3A929A3FBB0A427C4B3A53E911C799EF7F4D11EB7894D897E667C5631`.
- Actions run `46248266018` is the current remote APK build for this checkpoint; final CI SHA is recorded only after the run completes.

## 2026-11-29 continuation checkpoint

- LoRA downloads now resume safely after cancellation and LoRA deletion normalizes installed `.safetensors`/legacy `.lora` paths while respecting active model leases.
- Depth ControlNet no longer falls back to luminance; without a real depth vision model it fails explicitly, with a regression test covering this contract.
- Gallery now supports Recent, Oldest, Name, and Favorites sorting while retaining search, favorites, pagination, thumbnails, comparison, metadata, and export.
- Local verification: `:app:testDebugUnitTest` passed with 43 tests and `:app:assembleDebug` passed with ARM64 native output.
- Latest local APK SHA-256: `2E8B00323741B82401770A27C38548F0AFC2B6C8A62E8786B5FB7DA9A6D2EA26`.
- Latest source checkpoint: local `7d1f00a`; the remote API checkpoint is `ea081a20479521e6faf4af410aaab324b01388d0`.

## 2026-11-29 native recovery update

- `nativeUpscale` now discards a failed Vulkan upscaler and retries with a fresh CPU upscaler when the request enables Vulkan. This is compile-verified only; physical-device fallback execution is intentionally not claimed.
- Multi-ControlNet DGL jobs now include every selected ControlNet model when calculating the native file-access root, preventing valid models in sibling model directories from being rejected by the sandbox policy.
- The editor now exposes a CPU-only contiguous-color background-removal preview and saves it with `ai=false` metadata.
- The editor now keeps a bounded eight-state bitmap history for rotate/crop transformations and exposes image-level undo/redo separately from mask undo/redo.
- Generation queue persistence now round-trips model dependencies, LoRA paths/weights, ControlNet arrays, IP-Adapter references, Hires settings, sampler, scheduler, and core dimensions; legacy prompt-only records remain readable.
## V19.0 continuation checkpoint — multi-reference IP-Adapter

- Added a real DGL multi-reference graph path: each selected image is encoded independently and applied through a separate `ip_adapter::apply` binding. It is not prompt concatenation.
- Added JNI `nativeDglRunWithReferences` with named inputs `image0` through `image15` and input-count validation.
- Generation queue now preserves multiple temporary reference files, decodes them asynchronously, invokes the multi-reference graph, and cleans them up safely.
- Generation UI accepts multiple image selections through Android document picker and restores the selected file set from settings.
- The multi-reference route intentionally rejects unsupported combinations currently absent from the DGL path: ControlNet, LoRA, Hires.fix, and Img2Img.
- Verification: `:app:testDebugUnitTest` and `:app:assembleDebug` passed; ARM64 native CMake build passed. Local APK SHA-256: `C67813792E5E25AF6E1E447EA2196A2CF1ABF3FD6E2C056991E49B496245A521`.
- Runtime generation with real IP-Adapter model files remains unverified here because no model assets or physical target device are available.
- Final-head CI run `46254353135` succeeded with APK SHA-256 `df4b87836e15946e3c2d597da9899a0ed9102ba06af8242a2d3532c9d1b5caae`.

## Latest continuation — IP-Adapter reference role persistence

- Per-reference roles are now preserved through queued jobs and gallery metadata. This remains metadata and delivery preservation only; role-specific semantic conditioning is still not implemented.

## Latest continuation — character binding editor and reference delivery

- Character Studio now exposes and restores reference image path, linked LoRA ID, LoRA weight, and fixed seed fields when creating or editing a profile.
- Selecting a saved character now copies its reference image into both the legacy single-reference field and the ordered multi-reference list, preventing the selected reference from being dropped before queue creation.
- Added `CharacterStudioTest` coverage for profile JSON bindings, action targets, and safe region clamping.
- Local verification: `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=1` — PASS; ARM64 CMake/native build included.
- These changes preserve and deliver metadata/configuration; semantic role conditioning and real-model IP-Adapter inference remain unverified.

## Engine audit — Depth/OpenPose preprocessing

- The pinned stable-diffusion.cpp source exposes DGL `controlnet::apply` and control-image kind syntax, but does not expose an Android C API for Depth/OpenPose preprocessing.
- The app now bundles ONNX Runtime Android and TensorFlow Lite Android, with catalog-managed MiDaS ONNX and lightweight OpenPose TFLite preprocessors. Missing or invalid preprocessor files still cause an explicit failure; luminance and edge filters are not presented as AI depth/pose output.
- Depth is limited to MiDaS v2.1 Small CPU inference, and OpenPose is limited to a single 18-keypoint body model. Android device runtime and broader pose coverage remain unverified or incomplete.
## 2026-11-30 character sheet queue checkpoint

- Character Studio now exposes `시트 생성`, which queues four independent prompts: front, side, back, and expression sheet.
- The workflow uses the existing generation queue, model integrity checks, LoRA/ControlNet/IP-Adapter settings, and gallery completion path.
- This is four independent generation jobs, not an engine-level multi-region generation claim.
- Local verification: 80 unit tests, 0 failures/errors, Java compilation, Lint, ARM64 native build, and APK packaging passed.
- Local APK SHA-256: `DB35382D4CC7432FCD32CA7489241DF3F0D5360C2C51ECC506560A292D90F623`.

## 2026-11-30 OpenPose output compatibility

- `PosePreprocessor` now decodes both common NHWC and NCHW float32 heatmap layouts and rejects unsupported tensor shapes explicitly.
- Added `PosePreprocessorLayoutTest` coverage for both layouts and invalid keypoint channels.
- 상태: `IMPLEMENTED / TARGETED TEST VERIFIED`; 실제 TFLite 모델 다운로드·Android 런타임 추론은 별도 미검증이다.

## 2026-11-30 OpenPose compatibility CI checkpoint

- Actions `46417539696` verified the OpenPose tensor-layout change in the ARM64 APK build.
- 194 tests passed; Lint, JNI symbols, Vulkan linkage, ELF architecture, and APK integrity passed.
- APK SHA-256: `e31afa98af20e18d945c95c6570248ce9676b0d2267d3d672cd3b42822949094`.

## 2026-11-30 MiDaS output-grid compatibility

- Depth preprocessing accepts validated square output grids from common MiDaS exports and rejects malformed tensor lengths.
- 상태: `IMPLEMENTED / TARGETED TEST VERIFIED`; 실제 모델 파일 실행 및 Android 런타임은 별도 미검증이다.

## 2026-11-30 MiDaS output-grid CI checkpoint

- Actions `46419662028` verified the variable-output-grid change in the ARM64 APK build.
- 198 tests passed; Lint, JNI symbols, Vulkan linkage, ELF architecture, and APK integrity passed.
- APK SHA-256: `329ea17433ff6c60dc9df36b2e41b2350472b96c44730796b9f5bb64f3aaac2d`.

## 2026-11-30 MiDaS input-shape compatibility

- `DepthPreprocessor` reads static ONNX input dimensions when available and supports dynamic NCHW dimensions with a bounded 256px fallback.
- 상태: `IMPLEMENTED / TARGETED TEST VERIFIED`; 실제 모델 실행과 Android 런타임은 별도 미검증이다.

## 2026-11-30 MiDaS input-shape CI checkpoint

- Actions `46421808349` verified ONNX input-shape handling in the ARM64 APK build.
- 202 tests passed; Lint, JNI symbols, Vulkan linkage, ELF architecture, and APK integrity passed.
- APK SHA-256: `1e3f2a2a5a6e85b4e56aa5bc81e6ff90d90af6c70dd1ff03ab40968ca3cd0e1d`.

