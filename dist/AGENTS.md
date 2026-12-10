# 계산기 결과물 지침

- APK는 `assembleDebug testDebugUnitTest lintDebug` 통과 후 `app/build/outputs/apk/debug/app-debug.apk`에서 갱신한다.
- 파일명은 `FloatingCalculator-<versionName>-debug.apk`로 유지하고 버전·서명·정렬 확인 결과를 설치 점검 문서에 남긴다.
- `FloatingCalculator-source.zip`은 소스·설정·wrapper·문서만 포함한다. 생성 폴더·참고 APK·개인 설정·서명 키는 제외한다.
- `previews/`는 UI 검증 이미지다. 과거 APK·소스 ZIP은 `references/archive/releases/`에서 보존하고 `dist/`에는 현재 배포본을 둔다.
- APK·ZIP·미리보기 등은 기존 `.gitignore`를 따른다. 이 지침 파일 자체는 Git으로 관리한다.
