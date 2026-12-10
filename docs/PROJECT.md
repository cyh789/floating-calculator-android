# 계산기 프로젝트 구성

공통 규격의 역할별 색인이다. 앱 폴더만 보관한 경우에도 아래 상대 경로와 기존 실행기를 사용한다.

## 목적과 기술

직접 구현한 Android 플로팅 계산기. Java·Android 기본 View·Gradle을 사용한다. 기능과 설치 안내는 [README](../README.md), 변경 기준은 [AGENTS](../AGENTS.md)에 있다.

## 디렉터리 역할

| 역할 | 실제 위치 | Git 관리와 기준 |
| --- | --- | --- |
| 소스·리소스 | `app/src/main/java/`, `app/src/main/res/`, `app/src/main/AndroidManifest.xml` | 추적, Android 기본 배치 |
| JVM 테스트 | `app/src/test/java/` | 추적, 계산·편집·Robolectric 런타임 검증 |
| 기기 테스트 | 현재 없음 | 실제 테스트를 추가할 때 `app/src/androidTest/` 사용 |
| 도구·설정 | `tools/`, `gradle/`, 루트 Gradle 파일 | 추적, 기존 wrapper와 빌드 절차 유지 |
| 문서 | `docs/`, `작업기록.md` | 추적, 이 문서는 색인 |
| 결과물 | `dist/` | APK·소스 ZIP·미리보기는 로컬 보관, 지침은 추적 |
| 원본·참고 | `references/apk/` | 참고 APK는 로컬 보관, 자체 설치 APK와 구분 |
| 과거 작업본 | `references/archive/` | 로컬 보관, 당시 원본과 이력 보존 |
| 보존 검증 증거 | `references/analysis/` | 이전 최종 점검·독립 보관 자료; 현재 생성 보고서는 `app/build/reports/`와 구분 |
| 로컬 도구·키 | `.tools/` | Git 제외, SDK·JDK·캐시·개발용 키 |
| 생성물·개인 설정 | `.gradle/`, `build/`, `app/build/`, `local.properties` | Git 제외 |

소스·테스트는 [Android 기본 구조](https://developer.android.com/build/android-build-structure)를 따른다. `tools/`·`.tools/`·`references/`·`dist/`는 이 저장소에서 통일한 관리 경로다. 계산기는 이미 해당 소스 경로를 사용하여 이번 통일을 위한 소스 이동이 없다. 앱별 SDK·서명과 Gradle 빌드는 독립적으로 유지하고 사용하지 않는 폴더를 만들지 않는다.

과거 검증 자료는 `.tools`에서 `references/analysis/`로, 이전 APK는 `dist/archive`에서 `references/archive/releases/`로 실제 이동했다. Gradle wrapper·`app/build/`·Android 사용자 홈의 기존 키 경로를 유지하는 기술적 이유는 [개발 안내](DEVELOPMENT.md)에 기록한다.

## 실행과 검증

앱 폴더를 기준으로 실행한다. 경로가 다른 PC에서도 이 진입점이 기준이다.

| 작업 | 앱 단독 명령 |
| --- | --- |
| Check | `./tools/Build-Local.ps1 -Tasks help` |
| Test | `./tools/Build-Local.ps1 -Tasks testDebugUnitTest,lintDebug` |
| Build | `./tools/Build-Local.ps1 -Tasks assembleDebug,testDebugUnitTest,lintDebug` |
| Structure | `./tools/Test-Structure.ps1`, 로컬 ZIP 확인은 `-VerifySourceArchive` |

명령은 PowerShell 안에서 실행한다. `powershell -File`의 배열 전달 제약을 피하려면 위와 같이 스크립트를 직접 호출한다. 도구 준비와 새 clone 빌드는 [개발 안내](DEVELOPMENT.md), 설치·기기 확인은 [설치 점검](INSTALL_CHECK.md)을 따른다. Check도 연결 경로·캐시를 만들 수 있다.

## 독립 보관과 환경

[개발·환경 안내](DEVELOPMENT.md)와 [단독 보관 점검](STANDALONE_CHECK.md)을 기준으로 `.tools`를 포함한 앱 전체를 보관한다. Git clone·소스 ZIP에는 SDK·키·캐시가 포함되지 않는다. 저장소 루트의 실행기·다른 앱·OMX는 앱 빌드의 필수 의존성이 아니다.

## 현재 상태와 제한

1.0.4는 기본 플로팅 실행을 유지하며 최소 160×280dp(큰 글꼴은 한도 확대)와 불투명도 30~100% 슬라이더를 제공한다. 작은 창에서는 %·거듭제곱 행을 제외하고 전체 화면에 유지한다. 기존 크기·불투명도 설정은 보존한다. 설치 파일·이번 검증 결과와 실제 휴대폰의 남은 확인은 [설치 점검](INSTALL_CHECK.md)을 따른다.

앱 자동 검증과 실제 휴대폰 검증은 [설치 점검](INSTALL_CHECK.md)에서 구분한다. 내부 경로 통일에서 계산기의 소스·빌드 진입점은 기존 배치를 사용한다. 기존 검증 결과를 새 테스트 실행으로 세지 않으며, 작업 이력은 [작업기록](../작업기록.md)에 유지한다.

2026-10-19 실제 보관 자료 이동 후 Gradle 49개 작업·테스트 31개·Lint를 새로 통과했다. 설치 APK와 원본·키는 유지했다. 소스 ZIP은 최신 구성 문서·도구 지침·구조 검사를 포함해 갱신하며 전체 항목을 현재 파일과 대조한다.
