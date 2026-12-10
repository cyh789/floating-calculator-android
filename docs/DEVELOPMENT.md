# 개발 및 유지보수 안내

## 프로젝트 현황

- 작업 루트: 이 문서가 있는 `docs/`의 상위 계산기 폴더. 다른 위치로 복사해도 같은 상대 경로를 사용한다.
- 앱 이름: 플로팅 계산기
- 패키지: `com.floatingcalculator.app`
- 현재 버전: `1.0.4` / `versionCode 5`
- Java 17 호환 소스, Android 기본 View, Gradle 8.11.1, Android Gradle Plugin 8.9.2.
- `minSdk 26`, `compileSdk 36`, `targetSdk 36`.
- 앱 런타임의 외부 라이브러리 의존성은 없으며 테스트는 JUnit과 Robolectric을 사용한다.

## 디렉터리

```text
AI_MOBILE_APP/어플/계산기/
├─ AGENTS.md                    # 이후 작업을 위한 공통 지침
├─ README.md                    # 설치 및 사용 안내
├─ app/
│  ├─ build.gradle
│  └─ src/
│     ├─ main/                  # 앱 소스, Manifest, 리소스
│     └─ test/                  # 자동 테스트
├─ docs/
│  ├─ DEVELOPMENT.md            # 이 문서
│  └─ INSTALL_CHECK.md          # 최종 점검 결과와 휴대폰 검증 순서
├─ references/
│  ├─ README.md                 # 참고 APK의 출처·해시·보관 설명
│  ├─ apk/                      # 사용자가 제공한 원본 참고 APK
│  ├─ archive/                  # 이전 첨부본·작업본·배포본·문서 원문
│  └─ analysis/                 # 보존한 과거 검증 증거
├─ dist/
│  ├─ FloatingCalculator-1.0.4-debug.apk
│  ├─ FloatingCalculator-source.zip
│  └─ previews/                 # 런타임 테스트가 생성한 화면 이미지
├─ gradle/wrapper/              # Gradle wrapper
├─ tools/                       # 로컬 도구를 사용하는 빌드 진입점
├─ .tools/                      # SDK·JDK·Gradle·테스트 런타임·개발용 키, Git 제외
├─ build.gradle
├─ settings.gradle
├─ gradle.properties
├─ gradlew / gradlew.bat
└─ local.properties             # 이 PC의 SDK 경로, 소스 ZIP에서 제외
```

`.gradle/`, 루트 `build/`, `app/build/`는 Gradle이 필요할 때 만드는 생성 폴더다.
참고 APK, 보관 첨부본, 배포 파일 및 미리보기는 로컬에서 보존하고 Git 추적 대상에서는 제외한다.
Git 저장소는 `AI_MOBILE_APP` 루트에서 통합 관리한다. 앱 폴더에 별도 저장소를 만들지 않는다.

## 소스 역할

### 기본 실행과 전체 화면

1.0.2부터 앱 아이콘의 첫 실행·새 런처 intent는 Activity의 수신기 등록과 resume 이후 플로팅을 요청한다. 일반 resume·구성 변경은 같은 요청을 반복하지 않는다. 권한 설정 복귀 시 오버레이가 허용되면 시작하고, 알림 권한 거부도 시작을 막지 않는다.

서비스가 보내는 `showHistory` extra는 false인 전체 화면 전환도 포함한다. 이 extra 또는 `closeOverlay`가 있는 명시적 진입은 전체 화면을 유지한다. `onNewIntent`에서 이전 시작 대기를 즉시 취소하므로 늦은 알림 응답·READY가 화면 선택을 뒤집지 않는다. 실제 창 생성·접힘 복원은 기존 서비스의 ACTION_SHOW를 사용하며 새 권한·서비스 타입은 추가하지 않는다.

### 작은 창과 불투명도

1.0.3은 새 설정에서 224×360dp·불투명도 85%를 사용하고 리사이즈 최소 크기는 200×300dp다. 기존 `floating_window`의 크기·위치·불투명도 값은 보존한다. 화면의 안전 영역이 더 작으면 그 안으로 창을 맞추며 회전으로 저장된 선호 크기를 덮어쓰지 않는다.

compact 패널의 중복 제목과 %·거듭제곱 행을 제외하고 상하 패딩·창 제목줄·하단을 줄였다. 두 연산은 전체 화면과 엔진에 유지한다. 기본 숫자 5행은 최소 창에서도 들어가고, 공학 함수나 큰 글꼴은 기존 ScrollView로 접근한다.

하단 SeekBar는 불투명도 30~100%를 1% 단위로 즉시 반영·저장한다. 30%는 투명도 70%에 해당하며 100%는 불투명이다. `WindowManager.LayoutParams.alpha=1`을 유지하고 루트 View의 alpha만 조절한다. 저장값이 범위를 벗어나거나 유한수가 아니면 범위를 보정한다.

| 파일 | 책임 |
| --- | --- |
| `CalculatorEngine.java` | 수식 파싱, 연산 우선순위, 십진 계산, 공학 함수, 오류 처리 |
| `ExpressionEditor.java` | 숫자·연산자·소수·부호 전환 등의 수식 입력 편집 |
| `CalculatorState.java` | 전체 화면/플로팅 창의 공유 상태, 각도 단위, 계산 기록과 기기 저장 |
| `CalculatorPanel.java` | 두 화면이 공통으로 사용하는 계산기 버튼·수식·결과 UI |
| `MainActivity.java` | 전체 화면, 권한 요청, 플로팅 실행, 기록 화면 |
| `FloatingCalculatorService.java` | 오버레이 창, 실행 알림, 이동·크기·불투명도·접기·종료 및 정리 |

소스 기본 경로는 `app/src/main/java/com/floatingcalculator/app/`이다.
권한과 서비스 등록은 `app/src/main/AndroidManifest.xml`에서 확인한다.
화면을 제거할 때 `CalculatorPanel.dispose()`를 호출해 공유 상태 리스너를 해제한다.

## 로컬 개발 환경

현재 PC에서 사용하던 JDK·Android SDK·Gradle·테스트 의존성은 앱 내부 `.tools/`에도 복사했다.
로컬 복사본을 사용하는 권장 실행 방법은 다음과 같다.

```powershell
Set-Location -LiteralPath 'D:\workspace_ai\AI_MOBILE_APP\어플\계산기'
./tools/Build-Local.ps1
```

현재 `local.properties`는 앱 폴더를 기준으로 한 상대 경로의 Android SDK를 사용한다.

```properties
sdk.dir=.tools/android-sdk
```

SDK 위치가 바뀌면 `local.properties`의 `sdk.dir` 또는 `ANDROID_HOME`을 수정한다.
다른 PC에서는 JDK와 Android SDK platform 36 및 build tools를 준비하고 각 PC 경로를 지정한다.
보관 폴더·개발용 키·오프라인 의존성은 아래 표를 따른다. 기존 `LOCAL_FILES.md`의 환경 안내는 이 문서로 통합했으며 원문은 `references/archive/documents/LOCAL_FILES-2026-10-19.md`에 보존한다.

| 위치 | 내용과 보관 조건 |
| --- | --- |
| `.tools/android-sdk/` | SDK platform 36, build tools 35.0.0, platform tools·command-line tools·라이선스 |
| `.tools/jdk-20/` | Windows x64 JDK 20 로컬 복사본 |
| `.tools/gradle-home/` | Gradle 8.11.1 배포본과 Maven 의존성 캐시 |
| `.tools/robolectric/` | API 34 런타임 JAR·메타데이터, 오프라인 테스트 의존성 |
| `.tools/android-user/debug.keystore` | 기존 개발용 서명 키. Git·소스 ZIP에서 제외하고 유지 |
| `references/archive/workspaces/` | 이전 AI_CALCUL_APP·pip 작업본과 당시 보고서 |
| `references/archive/attachments/` | 이전 첨부본. 현재 입력은 `references/apk/` 사용 |
| `references/archive/releases/` | 과거 APK·갱신 전 소스 ZIP, 최신 설치본과 구분 |
| `references/analysis/` | 과거 최종·단독 보관 검증 원문. 당시 내용은 수정하지 않음 |

기본 빌드는 `assembleDebug testDebugUnitTest lintDebug`를 오프라인으로 실행한다. 실행 동안 JAVA_HOME·Android SDK/사용자 홈·Gradle 사용자 홈을 앱 내부로 지정하고 종료 시 복원한다. `tools/local-environment.init.gradle`은 보관한 Robolectric 런타임을 사용한다. 한글 경로용 영문 연결은 저장소 내부 `.local-build/calculator`, 단독 폴더에서는 임시 경로에 재생성하며 `-BuildPath`로 지정할 수 있다. 실제 파일은 계속 앱 폴더에 있다.

이 환경 백업은 Windows x64용이며 `.tools`를 포함한 앱 전체가 필요하다. 개발용 키를 배포용 키로 사용하지 않는다. 2026-10-17 수집 기록의 14,144파일·1,671,691,038bytes와 당시 해시는 `references/archive/file-transfer-2026-10-17.json`의 과거 증거다. 현재 폴더 총량이나 이번 새 실행 수치로 해석하지 않는다. 보관 자료 안의 옛 경로는 이력이며 현재 빌드 입력으로 사용하지 않는다.
상위 저장소가 없는 단독 복사본의 빌드·테스트도 통과했다. 보관 범위와 실행 조건은 [단독 보관 검증](STANDALONE_CHECK.md)에 기록한다.

### 기술별 경로 예외

소스·테스트·관리 폴더는 공통 기준을 사용한다. Gradle 설정·wrapper·`gradle/`과 Gradle 생성물 `app/build/`는 계산기의 빌드 계약이다. APKTool 앱처럼 루트 `build/`만 쓰도록 변경하지 않는다. `.tools/android-user/debug.keystore`는 Gradle이 Android 사용자 홈에서 찾는 기존 개발용 키이며, 다른 앱의 PKCS12 서명 방식에 맞춰 이동하거나 교체하지 않는다. `.tools/gradle-home/`·`robolectric/`도 실제 의존성이다. 이러한 내부 구성 차이는 앱 간 SDK·키 공유를 뜻하지 않는다.

### 구조와 소스 ZIP 확인

```powershell
./tools/Test-Structure.ps1
./tools/Test-Structure.ps1 -VerifySourceArchive
```

기본 검사는 SDK·상위 저장소·Git 없이 공통 배치·문서 상대 링크·PowerShell 구문을 확인한다. 두 번째 명령은 로컬 소스 ZIP의 모든 항목을 현재 파일 해시와 대조하고 필수 문서 누락·SDK·키·과거 원문·결과물 유입을 거부한다. 외부 URL·문서 앵커와 앱 기능·빌드·실기기 동작은 검사하지 않는다.

## 새 clone이나 소스 ZIP에서 빌드

`.tools`가 없는 복사본은 JDK 17 이상, Android SDK platform 36과 build tools를 별도로 준비한다. `JAVA_HOME`과 `local.properties`의 `sdk.dir` 또는 `ANDROID_HOME`을 해당 환경에 맞게 설정한다. 최초 의존성 준비에는 인터넷 연결이 필요하다.

Windows에서는 JDK·SDK·Gradle 사용자 캐시를 영문 경로에 두고, 한글 이름의 계산기 폴더는 영문 junction으로 연결해 빌드한다. `GRADLE_USER_HOME`이 한글 경로이면 쓰기 가능한 영문 캐시 경로로 지정한다. 연결은 같은 앱 폴더를 가리키며 소스·도구 복사본을 추가하지 않는다.

계산기 폴더로 이동한 뒤 아래 예제를 실행한다. 임시 폴더 경로까지 한글이면 `$calculatorBuildLink`를 쓰기 가능한 다른 영문 경로로 바꾼다. 기존 경로가 다른 대상을 가리키면 해당 경로를 덮어쓰지 않고 다른 연결 이름을 선택한다.

```powershell
$calculatorProject = (Resolve-Path -LiteralPath '.').Path
$calculatorBuildLink = Join-Path ([IO.Path]::GetTempPath()) 'calculator-source-build'
if ($calculatorBuildLink -match '[^\x00-\x7F]') {
    throw '쓰기 가능한 영문 연결 경로를 지정하세요.'
}
if (Test-Path -LiteralPath $calculatorBuildLink) {
    $calculatorExistingLink = Get-Item -LiteralPath $calculatorBuildLink
    if ($calculatorExistingLink.LinkType -ne 'Junction' -or $calculatorExistingLink.Target -ne $calculatorProject) {
        throw '다른 대상의 경로입니다. 다른 영문 연결 이름을 선택하세요.'
    }
} else {
    New-Item -ItemType Junction -Path $calculatorBuildLink -Target $calculatorProject | Out-Null
}
Set-Location -LiteralPath $calculatorBuildLink
./gradlew.bat --no-daemon assembleDebug testDebugUnitTest lintDebug
```

## 검증 기록과 범위

2026-10-13에 이 작업 폴더로 복사한 후 APK 빌드, 자동 테스트 29개, Android Lint를 통과했다.
이후 설치 전 점검에서 음수 결과의 거듭제곱 이어 쓰기와 짧은 창의 키패드 가독성을 보완했다.
현재 버전의 최종 검증 결과와 휴대폰에서 확인할 순서는 [설치 점검 문서](INSTALL_CHECK.md)에 기록한다.
2026-10-14 최종 `1.0.1` 빌드는 자동 테스트 31개와 Android Lint를 통과했고 APK 서명·정렬·버전 정보도 확인했다.
2026-10-17에는 앱 내부로 복사한 도구·의존성만으로 오프라인 빌드·테스트 31개·Lint를 다시 통과했다.
이번 빌드 APK와 기존 설치 APK의 SHA-256이 일치했으며 상세 수집 내역은 위 로컬 환경·보관 표와 당시 파일 수집 기록에 있다.
2026-10-18에는 빌드 작업을 실제 재실행해 테스트 31개·Lint를 다시 통과했고, 지침의 Windows 한글 경로 빌드 안내를 보완했다. 상세 결과는 [설치 점검](INSTALL_CHECK.md)에 기록한다.

2026-10-19 기본 플로팅 변경 후 1.0.2 빌드의 49개 작업을 모두 재실행했다. 새 실행/권한 회귀 11개를 포함한 총 42개 테스트와 Lint를 통과했다. 시작 대기 중 전체 화면 intent 후 resume 전 늦은 callback·READY 두 실패를 먼저 재현하고 수정했다.

2026-10-24 작은 창·불투명도 변경 후 1.0.3의 49개 빌드 작업을 모두 재실행했다. 총 49개 테스트와 Lint 이슈 0개를 확인했다. 최소 창의 큰 글꼴에서 지우기/공학 버튼 잘림, 오류 표시 시 하단 키 가림을 회귀로 재현하고 표시 영역·도구줄의 글꼴 대응과 여백을 보완했다. 최소 창·큰 글꼴·오류·전체 화면 렌더링을 확인했고 불투명도 비교 이미지는 Canvas 배경 합성 시뮬레이션으로 실제 기기와 구분한다.

| 테스트 | 개수 | 범위 |
| --- | ---: | --- |
| `CalculatorEngineTest` | 16 | 연산, 정밀도, 퍼센트·우선순위, 잘못된 수식 |
| `ExpressionEditorTest` | 7 | 숫자·연산자·소수·부호 등 입력 편집 |
| `CalculatorRuntimeTest` | 7 | 공유 상태, 음수 결과의 제곱 이어 쓰기, 복사·기록, 화면 배치, 창 생성·접기·종료와 정리 |
| `CalculatorCompactLayoutTest` | 8 | 최소 창 기본 키·공학 키·큰 글꼴·오류의 가독성·스크롤 접근 및 계산 |
| `MainActivityLaunchTest` | 11 | 기본 플로팅 실행, 권한 복귀·거부, 재생성·재실행, 전체 화면 유지와 늦은 콜백 취소 |
| `FloatingWindowPreferencesTest` | 5 | 작은 기본 창, 기존 설정 보존, 실제 리사이즈·불투명도 터치, 저장·재시작·접기·회전 |

런타임 검증은 Robolectric Android 14/API 34에서 수행한다.
`testDebugUnitTest` 실행은 `dist/previews/` 화면 이미지를 갱신한다.

- 테스트 보고서: `app/build/reports/tests/testDebugUnitTest/index.html`
- 테스트 XML: `app/build/test-results/testDebugUnitTest/`
- Lint 보고서: `app/build/reports/lint-results-debug.html`
- 빌드 APK: `app/build/outputs/apk/debug/app-debug.apk`

실제 휴대폰 검증은 아직 수행하지 않았다. 다음 검증에서는 아래 항목을 확인한다.

1. 다른 앱 위에 표시 권한을 허용한 후 창 열기, 거부/철회 후 안내와 종료.
2. 홈 화면·다른 앱에서 버튼 조작, 이동, 크기 조절, 접기·다시 펼치기.
3. 화면 회전, 긴 수식·결과, 글꼴 크기 변경 시 화면 배치.
4. 알림 권한 거부 시 창 실행, 알림의 종료 동작, 창을 닫은 뒤 서비스 정리.
5. 앱 재실행과 강제 종료, 제조사 배터리 정책에 따른 동작.

## 결과물 갱신

설치 APK는 빌드·테스트·Lint 통과 후 다음처럼 복사한다.
버전 변경 시 APK 파일명과 README 설치 경로도 함께 바꾼다.

```powershell
Copy-Item -LiteralPath 'app\build\outputs\apk\debug\app-debug.apk' `
    -Destination 'dist\FloatingCalculator-1.0.4-debug.apk'
```

`dist/FloatingCalculator-source.zip`은 최신 개발 소스를 복원할 수 있는 압축본이다.
루트의 Gradle 설정·wrapper·`.gitignore`·README·AGENTS, `app/src/`, `app/build.gradle`,
`docs/`, `tools/`, `references/` 바로 아래와 `references/analysis/`의 안내·지침 Markdown, `dist/AGENTS.md`를 포함한다. `docs/PROJECT.md`와 `tools/AGENTS.md`, 구조 검사도 빠짐없이 포함한다.
`.tools/`, `.gradle/`, `build/`, `app/build/`, `dist/`의 결과물, `local.properties`, 참고 APK, 보관 첨부본·배포본·과거 분석 원문·개인 인증·OMX 상태와 서명 키는 제외한다. 갱신 전 ZIP은 `references/archive/releases/`에서 보존한다.
압축을 풀고 각 PC의 SDK·JDK 환경을 설정한 뒤 위의 새 clone·소스 ZIP 빌드 절차를 따른다.

현재 설치 파일은 debug 서명이다. 스토어 배포 준비 시 버전·배포용 서명·서비스 설명을 별도로 정리한다.

## 2026-11-06 더 작은 창

1.0.4는 최소160×280dp, 큰 글꼴은 폭160×fontScale와 높이62+218×fontScale(dp) 이상으로 제한한다. 좁은 창에서 도구줄20dp·표시부52dp와 줄인 여백을 사용한다. 기존 크기/불투명도는 유지하고 표시·리사이즈 때 같은 하한을 적용한다. 숫자/주요 연산 14sp 이상, 기본 5행 전체 표시, 오류·공학 스크롤·1.5배 글꼴 회귀를 포함한54개 테스트 및 Lint0 통과. 증거: build/verification/smaller-overlay-2026-11-06/. 스크린샷은 Robolectric 렌더이며 실제 S25 Ultra 검증은 아니다.

FreeLLMAPI를 먼저 호출했다. 두 초안은 출력 한도로 미완료, 축소한 세 번째 요청(north)은 성공했다. 고정 영역까지 확대하는 계산안은 로컬 통합 시 수정했다. 경로 north=openrouter/cohere/north-mini-code:free, 재시도 nemotron=kilo/nvidia/nemotron-3.5-lightning:free. 합계 입력10952/출력8938/전체19890토큰(성공846 포함). Codex 지시·통합·검증 사용량은 별도다.
