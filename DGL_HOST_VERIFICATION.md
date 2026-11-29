# DGL 호스트 검증 기록

## 시도 일시

2026-11-29, Windows 개발 계정에서 CPU-only CMake 구성을 시도했다.

## 시도한 구성

```powershell
cmake -S native/stable-diffusion.cpp -B .host-dgl-build-2 -G Ninja `
  -DCMAKE_MAKE_PROGRAM=.android-sdk/cmake/3.22.1/bin/ninja.exe `
  -DCMAKE_C_COMPILER=.android-sdk/ndk/27.2.12479018/toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe `
  -DCMAKE_CXX_COMPILER=.android-sdk/ndk/27.2.12479018/toolchains/llvm/prebuilt/windows-x86_64/bin/clang++.exe `
  -DSD_BUILD_EXAMPLES=ON -DSD_WEBP=OFF -DSD_WEBM=OFF -DSD_VULKAN=OFF
```

## 결과

구성 단계에서 실패했다. NDK Clang은 컴파일러 식별까지 성공했지만 Windows 호스트 실행 파일 링크에 필요한 시스템 라이브러리를 찾지 못했다.

대표 오류:

```text
lld: error: unable to find library -lkernel32
lld: error: unable to find library -luser32
lld: error: unable to find library -lmsvcrt
lld: error: unable to find library -lgcc
```

따라서 이 컴퓨터에서 `sd_dgl_check` 또는 `sd_dgl_run`을 호출하는 호스트 실행 파일은 생성되지 않았다. Android ARM64 CMake/APK 빌드는 별도로 성공했지만, 그것은 호스트 DGL 실행 검증의 증거가 아니다.

추가한 `tools/dgl_host_smoke.cpp`를 로컬 NDK Clang으로 syntax-only 검사하는 시도도 했지만, NDK 툴체인은 Android용 표준 헤더 구성을 사용하므로 Windows 호스트의 `string.h`를 찾지 못했다. 이 테스트는 Ubuntu GitHub Actions runner에서 호스트 툴체인으로 실행하도록 분리했다.

## 다음 검증 경로

- Windows SDK와 호스트 C++ 툴체인이 승인된 개발 환경에 설치되면 CPU-only `sd-cli`를 구성한다.
- `.github/workflows/dgl-host.yml`에서 GitHub Actions Ubuntu CPU runner가 stable-diffusion.cpp를 고정 커밋으로 가져와 `sd_dgl_check`와 `sd_dgl_run` Tensor smoke test를 실행하도록 추가했다.
- 실제 IP-Adapter 모델 추론은 위의 모델 없는 DGL 검사와 별도 단계로 유지한다.

현재 상태는 `HOST_BUILD_BLOCKED`, Android native build는 `ARM64_COMPILE_VERIFIED`로 구분한다.
