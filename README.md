# 플로팅 계산기

다른 앱을 보면서 직접 버튼을 눌러 계산할 수 있는 Android 계산기입니다.
첨부된 Google 계산기 9.3 APK의 사용 방식을 참고해 새 프로젝트로 구현했습니다.
원본 Google APK를 수정하거나, 원본의 코드·아이콘·서명을 재사용한 앱은 아닙니다.

## 문서와 폴더

작업 루트는 이 README가 있는 폴더입니다. 복사한 위치에서도 같은 상대 경로를 사용합니다.

- [작업 지침](AGENTS.md): 앞으로 구현·수정·검증할 때 따르는 프로젝트 기준.
- [프로젝트 구성](docs/PROJECT.md): 공통 형식으로 정리한 소스·테스트·문서·결과물 경로와 실행 명령.
- [개발 안내](docs/DEVELOPMENT.md): 디렉터리, 소스 역할, 로컬 빌드 환경과 검증 현황.
- [개발 환경·파일 보관](docs/DEVELOPMENT.md): 내부 도구·오프라인 빌드와 과거 자료의 현재 보관 위치.
- [단독 보관 검증](docs/STANDALONE_CHECK.md): 계산기 폴더만으로 작업을 이어갈 수 있는 범위와 실제 검증 결과.
- [설치 전 점검 및 휴대폰 검증](docs/INSTALL_CHECK.md): 최종 점검 결과, 설치 순서와 저녁에 확인할 항목.
- [참고 자료 안내](references/README.md): 사용자가 제공한 원본 APK와 이전 첨부본 보관 위치.
- `app/`: 앱 소스와 테스트. `dist/`: 자체 앱 APK, 최신 소스 ZIP, 화면 미리보기.
- `references/apk/`: 원본 참고 APK. `references/archive/`: 이전 첨부본 보관.
- `references/analysis/`: 과거 검증 증거. 이전 배포본은 `references/archive/releases/`에 보관합니다.

`app/src/main/java`·`res`와 `app/src/test/java`는 [Android 기본 소스 구조](https://developer.android.com/build/android-build-structure)를 따릅니다. 오토클릭과 소스·테스트 및 관리 폴더 경로를 맞추며, 계산기 소스는 이미 이 경로에 있어 이동하지 않았습니다. `tools/`는 실행 스크립트, `.tools/`는 Git에 넣지 않는 로컬 SDK·JDK·키를 보관하는 이 저장소의 규칙입니다. 계산기는 Gradle 설정과 wrapper를 그대로 사용합니다.

## 설치 및 사용

1. `dist/FloatingCalculator-1.0.4-debug.apk`를 Android 휴대폰으로 옮겨 설치합니다. Android 8.0 이상이 필요합니다.
2. **플로팅 계산기** 앱 아이콘을 누르면 작은 계산기 창이 기본으로 열립니다.
3. 권한이 없으면 안내의 **설정 열기**를 눌러 **다른 앱 위에 표시**를 허용한 뒤 돌아옵니다. 허용하면 작은 창이 자동으로 열립니다. **나중에**를 선택하거나 권한을 허용하지 않으면 전체 화면 계산기를 사용할 수 있습니다.
4. Android 13 이상에서는 실행 알림 권한을 요청합니다. 알림을 거부해도 계산기 창은 사용할 수 있습니다.
5. 작은 창이 열리면 다른 앱을 사용하면서 계산합니다.

창 제목줄을 끌어 이동합니다. 오른쪽 아래 **↘**를 끌어 크기를 조절합니다.
가로 화면 등에서 창 높이가 부족하면 키패드를 위아래로 스크롤해 버튼을 사용합니다.
**−**는 접기, **↗**는 전체 화면, **×**는 창 종료입니다.
접힌 창은 눌러 다시 펼칠 수 있습니다. **하단 슬라이더**를 움직이면 불투명도를 **30~100%**로 조절합니다. 숫자가 낮을수록 뒤 화면이 잘 보이고, 100%는 불투명합니다. 크기와 불투명도는 다음 실행에도 유지됩니다.
알림의 **창 종료**로도 종료할 수 있습니다.

새 설정의 기본 창은 224×360dp, 불투명도는 85%입니다. 오른쪽 아래 **↘**를 왼쪽 위로 끌면 최소 **160×280dp**까지 줄일 수 있습니다. 이전 버전에서 저장한 크기·불투명도가 있으면 그대로 불러오므로 직접 줄이거나 슬라이더를 조절하세요. 화면이 작으면 창을 화면 안으로 맞춥니다.

작은 창에서 **%·거듭제곱 버튼 행**과 중복 제목을 제외해 세로 공간을 확보했습니다. 두 연산은 **↗ 전체 화면**에서 사용할 수 있습니다. 공학 함수를 펼치거나 큰 글꼴을 사용하면 키패드를 위아래로 스크롤할 수 있습니다.

창이 이미 열려 있거나 접혀 있으면 앱 아이콘으로 기존 창을 다시 사용합니다. 창의 **↗**, 계산 기록, 알림을 눌러 들어간 전체 화면에서는 자동으로 플로팅을 다시 열지 않습니다. 전체 화면에서 **플로팅 열기**를 누르면 작은 창으로 돌아갑니다.

## 계산 기능

- 사칙연산, 괄호, 소수, 부호 변경, 퍼센트, 거듭제곱
- 제곱근, sin/cos/tan, ln/log, π, e, DEG/RAD 전환
- 입력 중 결과 미리보기, 결과 복사, 최근 50개 계산 기록
- 전체 화면과 작은 창 사이의 수식·결과 공유
- 창 위치·크기·불투명도, 현재 수식, 각도 단위 저장

퍼센트는 `200+10%=220`, `200−10%=180`, `200×10%=20`으로 계산합니다.
복합 항 안의 퍼센트는 비율로 계산하므로 `200+10%×2=200.2`입니다.
음수 결과를 계산한 뒤 제곱을 이어 누르면 결과 전체를 밑으로 사용합니다. `2−5 → = → xʸ → 2 → =`는 `9`입니다.
일반 연산은 34자리 십진 정밀도로 계산하고 결과는 유효숫자 16자리로 표시합니다.
공학 함수는 유한 실수 범위에서 계산합니다. `e`는 자연 상수이며 결과의 `E`는 과학 표기입니다.

인터넷 권한과 광고가 없습니다. 계산 기록은 앱의 기기 내 저장소에 저장됩니다.
기록 화면에서 삭제할 수 있으며 앱을 삭제하면 기록도 삭제됩니다.

## 창모드 구현

Android의 기본 PiP는 앱 UI의 각 버튼을 직접 조작하는 계산기에 적합하지 않습니다.
이 앱은 `TYPE_APPLICATION_OVERLAY`와 사용자가 직접 시작하는 foreground service를 사용합니다.
배터리 절약 설정이나 제조사 정책에 따라 창이 종료될 수 있으며, 일부 보안 화면은 Android에서 오버레이를 숨깁니다.
강제 종료나 기기 재부팅 뒤에는 앱 아이콘을 다시 눌러 플로팅 창을 엽니다.

설치 파일은 테스트용 debug 서명입니다. Google 계산기와 함께 설치할 수 있는 별도 패키지(`com.floatingcalculator.app`)입니다.
스토어 배포에는 배포용 서명과 foreground service `specialUse` 심사 설명이 필요합니다.

## 개발 및 검증

- Java 17 호환 소스, Gradle 8.11.1, Android Gradle Plugin 8.9.2
- minSdk 26, compileSdk 36, targetSdk 36
- Android SDK를 지정한 `local.properties` 또는 `ANDROID_HOME` 설정 필요
- 로컬에 JDK 17 이상과 Android SDK platform 36 및 build tools가 있으면 빌드 가능

```powershell
./tools/Build-Local.ps1 # 이 PC에 복사한 .tools 사용
```

구조·앱 내부 문서 링크·소스 ZIP의 현재 내용을 확인하려면 앱 폴더에서 실행합니다. 이 검사는 SDK 없이도 동작하며 앱 테스트·빌드를 대신하지 않습니다.

```powershell
./tools/Test-Structure.ps1
./tools/Test-Structure.ps1 -VerifySourceArchive # 로컬 dist 소스 ZIP이 있을 때
```

`.tools`를 포함한 계산기 폴더 전체를 복사하면 Windows x64에서 같은 로컬 빌드 스크립트를 사용할 수 있습니다.
Git clone이나 소스 ZIP만 받은 경우에는 JDK와 SDK 환경을 준비하고 [별도 도구 환경의 빌드 절차](docs/DEVELOPMENT.md#새-clone이나-소스-zip에서-빌드)를 따릅니다. Windows의 한글 경로에서는 영문 연결 경로를 거쳐 Gradle wrapper를 실행합니다.
현재 SDK 경로 및 결과물 갱신 방법은
[개발 안내](docs/DEVELOPMENT.md)를 참고하세요.

빌드 결과: `app/build/outputs/apk/debug/app-debug.apk`

현재 `1.0.4`는 자동 테스트 **54개**와 Android Lint를 통과했습니다. 기존 49개에 더 작은 창·오류·공학 키·큰 글꼴과 축소 한도 회귀 5개를 추가했습니다.
Robolectric의 Android 14/API 34 런타임에서 화면 렌더링, 두 화면의 결과 공유, 복사,
플로팅 창 생성·접기·다시 펼치기·종료 및 권한 미허용 시 정리를 검증했습니다.
설치 APK의 서명·정렬·버전 정보도 확인했습니다. 자세한 기록은 [설치 점검 문서](docs/INSTALL_CHECK.md)에 있습니다.
`dist/previews`에 전체 화면, 가로 화면, 플로팅 창의 렌더링 이미지가 있습니다.
이는 실제 기기의 오버레이·foreground service 정책을 재현하는 테스트는 아닙니다.
연결된 휴대폰이 없어 실제 기기 테스트는 아직 수행하지 않았습니다.

참고한 Android 공식 문서:

- [PiP의 UI 상호작용](https://developer.android.com/develop/ui/views/picture-in-picture)
- [WindowManager 오버레이](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY)
- [Foreground service specialUse](https://developer.android.com/develop/background-work/services/fgs/service-types#special-use)

## 작업 이어가기

- [작업 기록](작업기록.md): 이전 채팅의 완료 내용, 위치 이전 기록과 다음 검증 항목.


1.0.4는 작은 창에서 숫자·주요 연산 글자 14sp 이상을 유지하며 글꼴 배율이 크면 최소 창도 확대합니다. 기본 면적(224×360dp)의 약 56%까지 줄이며 이전 최소 면적(200×300dp)보다 약 25% 작습니다. 가로·세로 각각 절반은 입력 가독성 때문에 허용하지 않습니다. 설치용 복사본은 저장소 루트 `최신버전/계산기/`에도 보관합니다. 갤럭시 S25 울트라 실제 기기 검증은 아직입니다.
