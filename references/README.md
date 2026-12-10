# 참고 자료

## 원본 APK

사용자가 제공한 Google 계산기 9.3 APK를 다음 위치에 보관한다.

`apk/Calculator_9.3+(967717812)_APKPure.apk`

- 용도: 화면 구성과 계산기 사용성을 참고하기 위한 입력 자료.
- 크기: 6,223,320 bytes.
- SHA-256: `165A991D8F33AD1CC24BF4EF47B895E1F7C428EEE9684080B4012AF213BCEC3D`.
- 자체 앱의 설치 파일은 `../dist/FloatingCalculator-1.0.1-debug.apk`다.

참고 APK를 수정하거나 자체 앱의 소스·아이콘·서명으로 재사용하지 않는다.
앱 구현의 기준은 프로젝트 루트의 `app/src/`다.

## 이전 첨부본 보관

이전 채팅에서 복사한 `.codex-remote-attachments` 폴더는 `archive/attachments/`로 옮겼다.
내부 APK는 위 원본과 SHA-256이 동일하다. 원본 보존을 위해 첨부본도 보관하며,
새 작업에서는 `apk/`의 파일을 기준으로 사용한다.
참고 APK와 보관 첨부본은 소스 배포 ZIP에 포함하지 않는다.

## 과거 작업본·배포본·검증 증거

| 현재 위치 | 내용 |
| --- | --- |
| `archive/workspaces/AI_CALCUL_APP/`, `archive/workspaces/pip/` | 이전 작업본과 당시 보고서 |
| `archive/releases/` | 이전 1.0.0 APK와 구조 정리 전 소스 ZIP |
| `archive/documents/LOCAL_FILES-2026-10-19.md` | DEVELOPMENT에 통합하기 전 로컬 환경 문서 원문 |
| `analysis/` | 단독 보관·최종 점검의 과거 원시 검증 자료 |

이전 1.0.0 APK의 SHA-256은 `11CBEAB414E3A270FF3EEB9A4709A51030089AC161158EEE13412FAA9B1D1406`이다. 현재 설치에는 `dist/`의 1.0.4을 사용하고 1.0.1·1.0.2는 `archive/releases/`에 보존한다. 2026-10-19에 과거 자료를 실제 이동했으며 이전 위치의 복사본·연결은 남기지 않았다. 당시 파일 내용과 경로 기록은 보존한다. 분석 증거의 범위는 [분석 자료 안내](analysis/README.md)를 따른다.

원본·과거 작업본·배포본·분석 원문은 기존 로컬 보관 자료이며 Git clone·소스 ZIP의 포함 대상으로 간주하지 않는다.
