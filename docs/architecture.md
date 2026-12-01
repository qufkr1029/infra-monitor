# 아키텍처

- 목적: Linux 자원 수집·저장, 최신값·이력의 웹 조회
- 운영: [README](../README.md)
- 구현 규칙: [코드 컨벤션](conventions.md)

## 실행 구조

```text
수집: Linux → Python 수집기 → Spring Boot API → PostgreSQL
조회: 브라우저 → Nginx Proxy Manager → Spring Boot API → PostgreSQL
```

- 수집 대상: 전체 CPU·메모리·루트 파일시스템
- 수집·화면 갱신: 기본 10초 주기
- 화면 제공: 백엔드 정적 파일, ES 모듈 로드
- 실행: Compose로 수집기·백엔드 운영
- 배포: Jenkins로 이미지 빌드·배포
- 독립 배포: `backend/Jenkinsfile`, `collector/Jenkinsfile`에서 해당 이미지·컨테이너만 교체
- 실행 설정: `deploy/compose.backend.yml`(백엔드), `deploy/compose.collector.yml`(A·B서버 공통 수집기)
- 자동 배포: main 웹훅 수신 후 마지막 성공 커밋과 서비스 관련 경로 비교, 수동 실행은 항상 배포
- Compose 프로젝트·네트워크 유지, 작업별 Compose 복사본으로 파일 덮어쓰기 충돌 방지
- B서버 수집기: Jenkins에서 latest 태그 이미지·전용 Compose를 SSH Pipeline Steps로 전송 후 load·교체
- 수집기 전송: A·B서버 모두 NPM HTTPS 주소 사용, A서버 프로젝트는 기존 `infra-monitor`, B서버는 `infra-monitor-collector`
- 이미지 정리: 교체 명령 성공 후 해당 서비스의 이전 이미지 제거, 현재·사용 중 이미지와 빌드 캐시는 유지
- DB: 외부 PostgreSQL

## 모듈별 책임

### 수집기

- `collector.py`: 초기화·수집·발행 흐름
- `settings.py`: 설정 읽기·검증
- `measurements.py`: 자원 측정
- `transport.py`: HTTP 전송
- Dockerfile: 수집기 모듈 전체 복사

### 화면

- `app.js`: 갱신·사용자 이벤트
- `api.js`: 통신·응답 검증
- `state.js`: 화면 상태
- `view.js`: 화면 렌더링
- `chart.js`: 차트 가공·렌더링
- `format.js`: 시간·수치 표시

### 백엔드

```text
Controller / Scheduler → Service → Repository → DB
```

- Controller: HTTP 요청·응답, 입력 검증
- Service: 업무 흐름·트랜잭션
- Repository: DB 조회·저장·삭제
- Entity: 저장 데이터·데이터 규칙
- DTO: API 요청·응답 형식
- Scheduler: 실행 주기·서비스 호출

```text
com.inframonitor
├─ metrics
│  ├─ api           # Controller, DTO
│  ├─ application   # Service, Mapper
│  ├─ domain        # Entity, 데이터 규칙
│  ├─ persistence   # Repository
│  └─ scheduling    # 주기 작업
└─ health           # 상태 확인
```

- 기능 간 호출: 서비스 경유
- Entity 입력·출력: 도메인 데이터 `MetricsData`
- API 변환: `MetricsMapper`
- API DTO: `MetricsRequest` / `MetricsResponse`
- 공통 코드·인터페이스: 실제 사용처가 생길 때 추가
- 유지 대상: 상태 확인 계층, 참고용 `schema.sql`
- 제외 계획: Flyway 도입

## 데이터·트랜잭션

- 서버 ID: 호스트명 사용, 서버 간 유일성 필요
- 중복 키: `host_id + collected_at`
- 시각 정밀도: 마이크로초로 절삭
- 중복 요청: 기존 값 유지
- 최신값 기준: `collected_at`
- 지연 도착: 과거 이력에 저장
- 저장·전송 단위: UTC·바이트·사용률 0~100
- 화면 단위: KST·GiB
- 저장 트랜잭션: 서버 지표·파일시스템을 함께 저장
- 성공 응답: 커밋 후 204
- 중복 확인: 쓰기 롤백 이후 조회
- DTO 변환: 조회 트랜잭션 내부에서 수행
- 보관 정책: 기본 7일 초과 지표를 1,000건씩 삭제
- 삭제 트랜잭션: 배치별 독립 실행
- 경계 변경 시 검증: 동시 중복 요청·지연 로딩

## 실패 처리

- 전송 제한: 3초
- 전송 실패: 실패 샘플 재전송 없이 다음 주기 새 샘플 전송
- 수집 지표·오류: 콘솔 출력만 수행, 별도 파일·전송 대기열 없음
- DB 실패: 요청 실패, 메모리 저장으로 대체 안 함
- 화면 조회 실패: 마지막 값 유지·오류 표시
- 삭제 실패: 해당 배치 롤백·다음 정기 실행에서 재시도

## DB 관리·확장

- 현재 스키마 관리: JPA `ddl-auto=update`
- 참고 DDL: [schema.sql](schema.sql), 엔티티 변경 시 동기화
- 자동 반영 불가 변경: SQL 직접 검토·적용
- 후속 검토: 비밀값 환경 주입·공통 오류·서버 식별·인증·알림·장기 집계
- 착수 조건: 관련 요구 확정, 현재 리팩터링에 자동 포함 금지
