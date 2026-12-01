# 코드 컨벤션

- 적용 대상: 신규·기존 코드
- 리팩터링 범위: 구조·스타일 함께 정리
- 역할·패키지: [아키텍처](architecture.md) 기준

## 공통 스타일

- 파일: UTF-8·LF·끝 개행
- 공백 4칸: Java·Python·Gradle·Jenkins
- 공백 2칸: 웹 파일·YAML
- 이름: 역할·단위 명시. 예: `collectedAt`, `totalBytes`
- 상수: 제한 시간·결측 기준·차트 크기에 의미 있는 이름 부여
- 시간 상수: `MS` 등 단위 명시
- 함수: 한 가지 책임, 불필요한 중첩 축소
- 주석: 코드 반복 설명보다 이유·제약 기록
- 의존성: 실제 필요 시에만 추가

## Java / Spring

### 이름과 객체

- 클래스: `PascalCase`
- 메서드·필드: `camelCase`
- 상수: `UPPER_SNAKE_CASE`
- 의존성 주입: 생성자·`final` 사용
- 요청·응답 DTO: 불변 `record` 우선
- 응답: Entity 직접 반환 금지
- 제어문: 중괄호 사용
- import: 와일드카드 제외, 그룹별 정렬

### 데이터 객체

- `~Request`: API 입력·검증. 예: `MetricsRequest`
- `~Response`: API 출력. 예: `MetricsResponse`
- `~Data`: 필요한 내부 전달 객체. 예: `MetricsData`
- Entity: 도메인 이름. 예: `ServerMetric`, `FilesystemMetric`
- 최상위 요청·응답 DTO: 별도 정의
- 공통 객체 재사용: 의미·구조 동일, 입력 검증과 무관할 때 허용
- 내부 전달: 매번 새 `Data` 객체를 만들 필요 없음

### 처리 기준

- 입력 검증: Bean Validation, DB 제약도 유지
- 읽기 전용 조회: `@Transactional(readOnly = true)`
- 조회 이름: 최신값·이력·대상 범위 명시. 예: `findLatestForAllHosts`
- DTO 변환: 서비스 또는 기능 내부 Mapper
- Entity 의존성: API DTO 참조 금지
- 예외 처리: 예상 가능한 오류만 처리
- DB 오류: 확인 없이 중복·성공으로 전환 금지
- HTTP 오류 변환: API 계층에서 처리

## Python

- 함수·변수·모듈: `snake_case`
- 클래스: `PascalCase`, 상수: `UPPER_SNAKE_CASE`
- 타입 힌트: 신규·변경 함수의 인자·반환값에 작성
- 측정 함수: 값 반환, 전송·콘솔 출력은 호출 측에서 처리
- 진입점: 초기화·수집·발행 흐름 조합
- 전송 실패: 표준 오류 출력 후 다음 주기 수집 계속, 별도 파일 기록 없음
- 설정: 시작 시 검증, 오류 기록 후 비정상 종료
- UTC 시각: 시간대 포함 datetime
- 주기 계산: monotonic 시계
- 네트워크: 제한 시간 설정
- I/O·파싱 오류: 구체적인 예외 처리

## JavaScript / 화면

- 변수·함수: `camelCase`, 상수: `UPPER_SNAKE_CASE`
- CSS 클래스·HTML id: `kebab-case`
- 선언: `const` 기본, 재할당 시 `let`
- 표기: 큰따옴표·세미콜론
- API 호출: HTTP 상태 확인·제한 시간 설정
- 응답 검증: 필수 필드·숫자 범위·시간·목록 항목 확인
- 잘못된 응답: 빈 데이터와 구분해 오류 처리
- 차트 함수: 데이터 가공·축·그래프·요약 분리
- 시각 파싱: 동일 값의 반복 파싱 방지
- 요청 순서: 식별·취소로 이전 응답의 덮어쓰기 방지
- 조회 실패: 마지막 값 유지 시 오류·지연 표시
- 외부 문자열: `textContent` 사용
- 사용자 조작: 키보드 접근 지원

## API·DB·설정

### API

- 기존 계약: 경로·JSON `snake_case` 유지
- 전송 단위: ISO 8601(시간대 포함)·바이트·사용률 0~100
- 저장 성공: 204
- 목록 조회: 200·배열, 빈 목록은 `[]`
- 단건 부재: 404
- 입력 오류: 400
- 서버 오류: 500
- DB 상태 확인 실패: 503
- 계약 변경: 수집기·화면·README 함께 확인

### DB·설정

- 테이블·컬럼: `snake_case`, 테이블은 복수형
- 저장 타입: 시각 `TIMESTAMPTZ`, 바이트 `BIGINT`
- 엔티티 변경: 참고용 [schema.sql](schema.sql) 갱신
- 환경변수: `UPPER_SNAKE_CASE`
- Spring 설정: 점 구분·`kebab-case`
- 새 비밀값: 실행 환경에서 주입
- 설정 문서: 기본값·단위·허용 범위를 README에 기록

## 예외·로그

- 실패 처리: 무시·성공 전환 금지
- 예외 스택: 처리 책임이 있는 경계에서 기록
- Java 로그: SLF4J 매개변수 방식
- INFO: 주요 운영 사건
- WARN: 복구 가능한 이상
- ERROR: 작업 실패
- DEBUG: 상세 진단
- 노출 금지: 비밀번호·토큰·요청 전체·내부 SQL

## 검증 명령

- 실행 위치: 프로젝트 루트
- 기본 검증: 변경 코드 확인 + 해당 영역 빌드 또는 문법 검사
- Java: `.\backend\gradlew.bat -p backend build` (`JAVA_HOME`: JDK 25)
- 화면 문법: `Get-Content -Raw 파일.js | node --input-type=module --check` (PowerShell)
- 수집기 문법: `python -m compileall -q collector`
- Compose(백엔드·수집기 통합): `docker compose --project-directory . -f deploy/compose.total.yml config --quiet`
- Compose(수집기): `COLLECTOR_IMAGE`에 이미지 태그 지정 후 `docker compose -f deploy/compose.collector.yml config --quiet`
- 문서: 내용·링크 확인, 빌드 생략
- 사전 조건: 검증별 실행 도구 설치
- 검증 결과: 문법·빌드·동작 구분
- 자동화 테스트: 현재 미구성
- 추가 검증: 구체적인 오류 가능성이 있을 때만, 이유를 먼저 설명
- 별도 요청 시 수행: 브라우저·임시 서버·복잡한 비교·DB 연동 검증
- 환경 문제: 중단 후 제한 보고, 검증용 환경·도구 임의 추가 금지
- 검증 불가: 미실행 항목·이유 보고

## 도구·후속 기능

- 미도입: 자동 포맷터·린터·공통 오류 응답
- 도입 조건: 별도 요구 확인, 문서 언급만으로 도입 금지
