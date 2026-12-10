# 계산기 앱 소스와 테스트 지침

- 앱 루트의 README·AGENTS와 `docs/DEVELOPMENT.md`를 따른다. `app/build/`는 생성물이므로 직접 수정하지 않는다.
- `build.gradle`의 SDK·버전·Java 설정과 Manifest의 패키지·서비스 설정은 함께 확인한다. 의존성 추가는 실제 필요 범위로 제한한다.
- 계산 규칙은 `CalculatorEngine`, 입력 규칙은 `ExpressionEditor`, 화면 간 공유는 `CalculatorState`에 둔다. 전체 화면과 오버레이는 `CalculatorPanel`을 공유한다.
- UI 변경은 짧은 가로 창과 긴 수식도 고려하고 서비스·패널 제거 시 리스너와 예약 작업을 정리한다.
- 코드·리소스·빌드 변경 후 로컬 도구 포함 환경에서는 앱 루트의 `./tools/Build-Local.ps1`로 `assembleDebug testDebugUnitTest lintDebug`를 실행한다. 새 clone·소스 ZIP은 `../docs/DEVELOPMENT.md`의 별도 도구 환경 절차를 따른다. Windows 한글 경로에서 wrapper를 직접 실행하지 않는다. 세부 지침은 `src/main/AGENTS.md`, `src/test/AGENTS.md`를 확인한다.
