# Gradle wrapper 지침

- wrapper는 재현 가능한 빌드 진입점이다. `gradlew`, `gradlew.bat`, `wrapper/gradle-wrapper.properties`와 JAR을 함께 관리한다.
- Gradle 버전 변경은 Android Gradle Plugin·JDK 호환성과 앱 빌드를 확인하고 개발 문서도 갱신한다.
- wrapper 파일을 로컬 SDK 경로나 캐시 경로로 대체하지 않는다. 다운로드 출처는 공식 배포를 사용한다.
- 단순 문서 작업에서 wrapper나 버전을 변경하지 않는다.
