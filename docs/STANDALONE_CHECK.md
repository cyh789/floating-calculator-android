# 계산기 폴더 단독 보관 검증

검증일: 2026-10-17.

## 결론과 보관 범위

현재 계산기 앱의 수정·APK 빌드·JUnit/Robolectric 테스트·Lint에는 **`.tools`를 포함한 계산기 폴더 전체**가 있으면 된다. 이전 `AI_CALCUL APP`, 초기 `pip`, 외부 Android SDK·시스템 JDK·사용자 전역 Gradle/Maven 캐시의 파일은 필요하지 않다.

실제 보관 대상은 `D:\workspace_ai\AI_MOBILE_APP\어플\계산기` 전체다. Windows x64용 JDK와 도구가 포함되어 있다. Windows에 기본 제공되는 PowerShell 5.1로도 실행을 확인했다. 다른 운영체제용 도구나 에뮬레이터는 포함하지 않는다. 실제 휴대폰 검증은 별도이며 연결용 adb는 내부 SDK에 있다.

Git clone과 `dist/FloatingCalculator-source.zip`에는 `.tools`, 개발용 키와 로컬 자료가 들어 있지 않다. 이 두 가지를 전체 환경 백업으로 대신하지 않는다. 기존 Git 커밋 이력까지 보관하려면 `AI_MOBILE_APP` 저장소 루트의 `.git`도 필요하다. 앱 내부에는 별도 Git 저장소를 만들지 않는다.

## 이번 검증 방법

1. 상위 저장소·다른 앱을 포함하지 않고 계산기 폴더만 임시 위치의 `independent/단독 계산기`로 복사했다. 프로젝트 `.gradle`, 기존 `build` 출력과 경로에 묶인 Gradle 변환 캐시는 제외했다.
2. 새로 만든 빈 디렉터리를 JVM의 `user.home`으로 지정해 기존 사용자 `.m2`·`.android` 등을 사용하지 않도록 했다. `PATH`에는 Windows 기본 도구 경로만 남겼다.
3. Windows PowerShell 5.1에서 복사본의 `tools/Build-Local.ps1`을 실행했다. SDK·JDK·Gradle 캐시·테스트 런타임·키는 복사본 내부를 사용하고, Gradle과 Robolectric은 오프라인 모드로 실행했다.
4. 저장소가 없는 한글·공백 경로에서 영문 임시 junction이 자동 생성되는 것도 확인했다. 이 연결은 실행 시 재생성할 수 있으며 보존할 개발 데이터가 아니다. 외부 작업 폴더를 삭제하거나 시스템 설정을 변경한 검증은 아니다.

## 결과

| 항목 | 이번 결과 |
| --- | --- |
| APK 빌드 | 통과 |
| 자동 테스트 | 31개, 실패·오류·생략 0개 |
| Lint | 이슈 0개 |
| 단독 빌드 APK와 기존 설치 APK | SHA-256 동일 |
| 내부 연결 파일 | 계산기 폴더 내부에 junction/symlink 없음 |
| 외부 작업 경로 | 현재 실행 설정에 직접 참조 없음. 과거 문서·보관본의 경로는 이력 데이터 |

APK SHA-256: `C15F5895B32F7EC167666AE84D63F267A2739DAD974091E7130A1375C55B79B0`.

원시 로그·테스트 XML·Lint XML·결과 JSON은 로컬의 `.tools/portability-check/`에 보관했다.
2026-10-19 구조 정리 후의 현재 위치는 `references/analysis/portability-check/`다. 당시 기록의 내용·날짜·경로 문자열은 변경하지 않았다. 기존 `LOCAL_FILES.md` 안내는 [개발 안내](DEVELOPMENT.md)에 통합했다.
검증용 TEMP 사본의 삭제는 자동 승인 검토에서 정책상 차단되어 남아 있다. 이 사본과 그 연결 경로는 계산기 작업에 필요하지 않으며 보관할 필수 데이터에도 해당하지 않는다.

## 실행

2026-10-19에는 앱 내부의 자료 역할을 통일하고 현재 위치에서 전체 빌드·테스트 31개·Lint를 새로 실행했다. 이번에 별도 경로로 SDK 전체를 다시 복사해 빌드한 것은 아니다. 새 `tools/Test-Structure.ps1`은 SDK·상위 저장소·Git 없이 경로·문서·구문을 확인하고, `-VerifySourceArchive`는 로컬 ZIP의 현재 파일 포함과 해시를 확인한다. 기존 단독 환경 빌드 증거는 위 과거 기록과 구분한다.

계산기 폴더에서 `./tools/Build-Local.ps1`을 실행한다. 상위 저장소가 없어도 실행 가능하다. 한글 경로의 영문 연결은 저장소가 있으면 `.local-build/calculator`, 없으면 Windows 임시 폴더에 자동 생성한다. 임시 폴더 경로까지 한글인 환경에서는 `-BuildPath 'D:\calculator-build-link'`처럼 쓰기 가능한 영문 연결 경로를 지정한다. 실제 파일은 계속 계산기 폴더 내부에 있다.
