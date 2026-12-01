# infra-monitor

Linux 호스트 전체 CPU·메모리와 루트 파일시스템(`/`)을 수집하는 초기 데모입니다.
Python 수집기가 10초마다 지표를 콘솔에 출력하고 Spring Boot 백엔드로 전송합니다.
백엔드는 PostgreSQL에 수집 지표를 저장합니다. `/`에서 서버별 최신값을 보여주는 웹 화면을 제공합니다.

## 구성

- `collector/`: Python 3.15, 표준 라이브러리 기반 수집·콘솔 출력·HTTP 전송. 실행·설정·측정·전송 모듈로 분리
- `backend/`: Java 25, Spring Boot 4.2.0, Gradle 9.8.0, Spring Data JPA + Hibernate, Spring Web MVC·Validation, PostgreSQL
- `backend/src/main/resources/static/`: HTML·CSS·JavaScript 모니터링 화면. 별도 프런트엔드 빌드나 외부 CDN 없음
- `deploy/compose.backend.yml`: 백엔드만 실행. 호스트에 공개하는 포트는 없습니다.
- `deploy/compose.collector.yml`: A·B서버 공통 수집기 실행
- `backend/Jenkinsfile`: 백엔드 독립 빌드·배포
- `collector/Jenkinsfile`: A·B서버 수집기 빌드·배포

A·B서버 수집기는 모두 `https://infra.134.185.112.165.nip.io/api/metrics`로 전송합니다.
백엔드는 기본 네트워크와 기존 `npm-network`에 함께 연결합니다. 수집기는 기본 네트워크만 사용합니다.
호스트 포트는 공개하지 않으므로 기존 WAS의 8080 포트와 충돌하지 않습니다.
수집기와 백엔드 사이의 Compose 시작 순서 의존성은 없습니다.

## Jenkins 배포 설정

Jenkins 작업 두 개는 같은 Git 저장소와 `*/main` 브랜치를 사용합니다.

- 백엔드 작업 `infra-monitor-backend`: Script Path `backend/Jenkinsfile`
- 수집기 작업 `infra-monitor-collector`: Script Path `collector/Jenkinsfile`
- 저장소 URL: `https://github.com/qufkr1029/infra-monitor.git`
- Definition: Pipeline script from SCM, SCM: Git
- 기존 통합 작업 `infra-monitor`는 비활성 상태로 유지합니다. 루트의 통합 Jenkinsfile은 제거했습니다.

파일 이동을 반영할 때 Jenkins 웹에서 두 작업의 Script Path도 위 경로로 변경해야 합니다.
Jenkinsfile은 이동 후에도 저장소 루트에서 명령을 실행하므로 이미지 빌드 경로는
`./backend`, `./collector`를 그대로 사용합니다.

두 작업은 A서버의 Docker 엔진과 각 작업의 같은 작업 공간에서 빌드·배포해야 합니다.
Jenkins 컨테이너에서 Docker 소켓과 CLI·Compose에 접근할 수 있어야 합니다.
여러 노드를 사용하면 두 Jenkinsfile의 `agent any`를 A서버 전용 라벨로 변경합니다.
Jenkins 실행 계정은 `/home/ubuntu/docker/projects/infra-monitor`에 쓰기 권한이 필요합니다.
A서버에 복사한 Compose 파일의 소유권은 Jenkins가 설정합니다. 기본값은 `1001:1001`입니다.
A서버에서 `id ubuntu`로 확인한 UID·GID가 다르면 Jenkins 실행 환경의
`A_DEPLOY_OWNER`를 해당 `UID:GID`로 지정합니다. Jenkins 실행 계정에는 파일 소유권을 변경할 권한이 필요합니다.

백엔드는 서버에 있는 `gradle:9.8-jdk25-alpine` 이미지의 Gradle로 빌드합니다.
Docker 빌드에서는 Wrapper를 실행하지 않아 Gradle 배포판을 별도로 다운로드하지 않습니다.
최종 실행 이미지는 `eclipse-temurin:25-jre-alpine`입니다.
기존 Docker 빌더에서도 실행되도록 BuildKit 전용 옵션은 사용하지 않습니다.
소스 복사 전에 의존성을 해석하는 단계를 분리해 해당 Docker 레이어를 재사용합니다.
Gradle 캐시는 이미지의 기본 볼륨 경로 대신 `/opt/gradle-cache`에 저장해 기존 빌더에서도 레이어에 남깁니다.
`dependencies` 단계가 모든 라이브러리 JAR를 미리 다운로드하는 것은 아니므로 실제 빌드에서 추가 다운로드가 발생할 수 있습니다.
로컬 개발용 Gradle Wrapper도 9.8.0으로 맞췄으며, PC에 해당 배포판이 없으면 최초 실행 시 다운로드합니다.

## 독립 배포 동작

백엔드는 백엔드 이미지만 빌드하고, 수집기는 수집기 이미지만 빌드합니다.
서버에 배포하는 파일 이름도 원본 역할과 일치시킵니다.

- A서버 백엔드: `/home/ubuntu/docker/projects/infra-monitor/compose.backend.yml`
- A·B서버 수집기: `/home/ubuntu/docker/projects/infra-monitor/compose.collector.yml`

백엔드 작업은 `deploy/compose.backend.yml`만 복사합니다.
수집기 작업은 `deploy/compose.collector.yml`에 이번 이미지 태그를 기록해 A·B서버에 배포합니다.
서버의 배포 폴더와 기존 `.env` 위치는 유지합니다.
A서버 수집기는 `-p infra-monitor`를 지정해 기존 프로젝트의 컨테이너를 이어서 교체합니다.
백엔드도 프로젝트 `infra-monitor`를 유지하며, B서버 수집기 프로젝트는 `infra-monitor-collector`입니다.
서로의 서비스를 다른 Compose 파일에서 관리하므로 orphan 경고가 표시될 수 있습니다.
`--remove-orphans`나 `down`을 사용하지 않고 대상 서비스만 교체합니다.
기존 `docker-compose*.yml`은 자동 삭제하지 않지만 새 Jenkins 작업에서는 더 이상 사용하지 않습니다.
서비스 이름과 `--no-deps`를 지정해 대상 컨테이너만 교체합니다.
백엔드 컨테이너 이름은 `infra-monitor-backend`, A·B서버 수집기는 각각 `infra-monitor-collector`입니다.

두 작업은 Generic Webhook Trigger와 `infra-monitor-webhook-token` Credentials를 사용합니다.
GitHub의 main push 웹훅은 두 작업을 모두 호출하지만 각 작업이 마지막 성공 커밋과 현재 HEAD를 비교합니다.

- 백엔드: `backend/`, `deploy/compose.backend.yml` 변경 시 빌드·배포
- 수집기: `collector/`, `deploy/compose.collector.yml` 변경 시 빌드·배포
- 각 Jenkinsfile은 해당 서비스 폴더에 포함되므로 변경 감지 대상입니다.
- 문서만 변경하면 `Service changes: false`를 출력하고 빌드·배포를 생략합니다.
- 이전 성공 커밋이 없거나 Build Now로 수동 실행하면 배포합니다.
- 변경 비교 실패 시 작업은 실패합니다. 배포 실패 후에는 마지막 성공 커밋부터 다시 비교합니다.

각 작업을 처음 한 번 실행하면 Jenkinsfile의 트리거가 등록됩니다.
GitHub 웹훅은 기존 `/generic-webhook-trigger/invoke?token=<토큰>` 주소와 Push events 설정을 유지합니다.
같은 서비스는 `disableConcurrentBuilds()`로 중복 실행을 막습니다.
기존 통합 작업과 새 작업은 동시에 실행하지 않습니다.
배포 명령이 성공하면 해당 서비스 저장소의 이전 이미지 태그와 교체 전 이미지를 정리합니다.
현재 이미지와 다른 프로젝트 이미지는 정리하지 않으며 강제 삭제도 하지 않습니다.
사용 중이거나 삭제에 실패한 이미지는 로그를 남기고 유지합니다. 빌드 캐시는 정리하지 않습니다.

수동 운영 시에도 위의 서비스별 Compose 복사본과 서비스 이름을 지정합니다.
`down`은 같은 프로젝트의 다른 서비스에 영향을 줄 수 있으므로 독립 배포에 사용하지 않습니다.
백엔드 재시작 동안 수집기는 측정·콘솔 출력을 계속하지만 전송 실패 지표는 재전송하지 않습니다.
백엔드 복구 후 새 지표부터 전송하므로 해당 기간 DB 이력에는 공백이 생길 수 있습니다.

## 배포 후 서버에서 확인

배포 전에 기존 `npm-network`가 있어야 합니다. 기존 NPM·boot 서비스가 쓰는 네트워크를 그대로 연결합니다.

```bash
docker network inspect npm-network
```

```bash
cd /home/ubuntu/docker/projects/infra-monitor
docker compose -p infra-monitor -f compose.collector.yml ps
docker compose -p infra-monitor -f compose.collector.yml logs -f --tail=10 collector
```

백엔드 기동과 지표 수신은 수집기 컨테이너에서 내부 API로 확인합니다.

```bash
docker compose -f compose.backend.yml logs --tail=30 backend
docker compose -p infra-monitor -f compose.collector.yml exec collector python -c 'import urllib.request; print(urllib.request.urlopen("https://infra.134.185.112.165.nip.io/api/health", timeout=3).read().decode())'
docker compose -p infra-monitor -f compose.collector.yml exec collector python -c 'import urllib.request; print(urllib.request.urlopen("https://infra.134.185.112.165.nip.io/api/metrics/latest", timeout=3).read().decode())'
```

`/api/health`는 DB 연결까지 정상이면 `{"status":"UP"}`을 반환하며, DB 연결 실패 시 HTTP 503입니다.
최신값은 DB에 지표가 없으면 `[]`이며,
수신 후 `metrics.host_id`가 `prod-web-01`인 항목과 `received_at`이 표시됩니다.
백엔드 준비 전 전송에 실패하더라도 수집은 계속되며 다음 주기에 새 지표 전송을 시도합니다.

첫 지표는 시작 약 10초 후 출력됩니다. 로그 보기를 종료하려면 `Ctrl+C`를 누릅니다.
수집기는 백그라운드에서 계속 실행됩니다.

```bash
# 상태 확인
docker compose -p infra-monitor -f compose.collector.yml ps

# 수집기만 중지
docker compose -p infra-monitor -f compose.collector.yml stop collector
```

## Nginx Proxy Manager 연결

NPM 컨테이너도 기존처럼 `npm-network`에 연결되어 있어야 합니다.
Proxy Host에 사용할 도메인을 등록하고 다음 값을 지정합니다.

- Scheme: `http`
- Forward Hostname / IP: `infra-monitor-backend`
- Forward Port: `8080`

`infra-monitor-backend`는 공유 네트워크에 지정한 백엔드 접근용 별칭입니다. 프로젝트와 역할을 구분하도록 사용합니다.
별도의 `ports` 설정이나 호스트 포트 추가 공개는 필요하지 않습니다.
연결 후 해당 도메인의 `/`에서 모니터링 화면을 볼 수 있습니다.
`/api/health`와 `/api/metrics/latest`로 API를 직접 확인할 수도 있습니다.
현재 백엔드에는 API 인증이 없으므로 외부에서 접근할 때는 NPM의 Access List 등으로 접근 대상을 제한합니다.

참고: [Docker Compose 외부 네트워크](https://docs.docker.com/compose/how-tos/networking/#use-an-existing-network).

## 모니터링 화면

- 주소: NPM에 설정한 도메인의 `/`
- 서버를 선택해 전체 CPU·메모리 사용률과 루트 파일시스템 사용량 확인
- 그래프 Y축은 0·25·50·75·100%, X축은 조회 구간의 시간을 5개 눈금으로 표시(KST)
- 자원 카드를 선택하면 최근 1·5·10·30분·1·3·6·12·24시간의 사용률 추이와 구간 평균·최고값 표시
- DB 이력을 조회하므로 화면을 새로 열어도 과거 추이를 표시. 30초 초과 수집 공백은 그래프 선을 연결하지 않음
- 파일시스템별 사용·전체·가용 용량을 GiB 단위로 표시
- 마지막 수집·백엔드 수신 시각은 한국 시간(KST)으로 표시
- 화면은 10초마다 자동 조회하며 새로고침 버튼으로 즉시 조회 가능
- 선택한 서버의 수집 시각이 30초 이상 지났으면 수집 지연으로 표시
- API 조회 실패 시 마지막 조회값을 유지하고 오류 표시. 다음 자동 조회에서 복구 시도
- DB에 지표가 없으면 수집 대기 표시. 백엔드 재시작 후에도 저장된 최신값 표시

화면은 `/api/metrics/latest`와 `/api/metrics/history/{hostId}?minutes=5`를 같은 도메인에서 호출합니다. NPM에서 API 응답 캐싱은 사용하지 않습니다.
지연 판정은 브라우저 시각과 수집 시각을 비교하므로 서버·사용자 PC 시각이 맞아야 합니다.

## 설정

기본 수집 간격은 10초입니다. 배포 폴더에서 `.env`를 만들면 변경할 수 있습니다.
이 파일은 Jenkins가 덮어쓰지 않습니다.

```bash
cd /home/ubuntu/docker/projects/infra-monitor
nano .env
# 기존 DB 설정을 유지하고 COLLECTION_INTERVAL_SECONDS를 원하는 값으로 수정 후 적용
docker compose -p infra-monitor -f compose.collector.yml up -d --no-deps collector
```

최초 Jenkins 배포 후에는 서버의 Compose 파일과 로컬 이미지로 재실행할 수 있습니다.
`docker compose restart`는 기존 컨테이너 재시작이며 새 이미지나 환경변수를 적용하지 않습니다.

## PostgreSQL 설정

대상은 B서버 PostgreSQL 18, `168.107.17.252:5432`, DB `infra-monitor`, 사용자 `postgres`입니다.
DB 자체는 미리 생성되어 있어야 합니다. 없다면 B서버에서 관리자 계정으로 생성합니다.

```sql
CREATE DATABASE "infra-monitor";
```

접속 정보와 비밀번호는 `backend/src/main/resources/application.properties`에 설정합니다.
현재 제공받은 접속값이 반영되어 있으며 비밀번호 변경 시 이미지를 다시 빌드·배포합니다.
비밀번호에 포함된 `#`는 properties 값 중간에 있을 때 주석으로 처리되지 않습니다.

수집 간격 또는 DB 주소·이름·사용자를 바꾸려면 A서버의
`/home/ubuntu/docker/projects/infra-monitor/.env`에서 아래 값을 변경할 수 있습니다.

```dotenv
COLLECTION_INTERVAL_SECONDS=10
DB_HOST=168.107.17.252
DB_PORT=5432
DB_NAME=infra-monitor
DB_USER=postgres
```

B서버가 A서버에서 오는 PostgreSQL 연결을 허용해야 합니다. 연결 문제 발생 시 B서버의
리스닝 설정·`pg_hba.conf`·방화벽에서 A서버의 접속을 확인합니다.

DB 구조의 기준은 `ServerMetric`, `FilesystemMetric` JPA 엔티티입니다.
백엔드가 시작되면 Hibernate의 `spring.jpa.hibernate.ddl-auto=update`로 필요한 테이블·컬럼·인덱스 변경을 시도합니다.
계정에는 해당 DB의 구조 생성·변경 및 읽기·쓰기 권한이 필요합니다. DB 자체는 미리 생성해야 합니다.
엔티티에 테이블·컬럼 이름, NULL 허용 여부, 유일 인덱스, 값 범위 CHECK, 외래키·삭제 연쇄와 `@Comment`를 정의합니다.
`@Comment`는 테이블·컬럼의 한국어 설명이며, 신규 생성 시 Hibernate가 DB 코멘트를 작성합니다.

- `server_metrics`: 서버 ID, 수집·수신 시각, CPU 사용률, 메모리 전체·사용·가용량과 사용률
- `filesystem_metrics`: 파일시스템 지표 ID, 서버 지표 ID, 목록 순서, 마운트 경로, 전체·사용·가용량과 사용률

`ServerMetric`과 `FilesystemMetric` 엔티티를 일대다/다대일 관계로 연결하고,
Spring Data JPA 저장소와 Hibernate의 cascade로 함께 저장합니다.
조회 결과는 트랜잭션 안에서 기존 API DTO로 변환하며, 엔티티 자체를 JSON으로 노출하지 않습니다.

한 수집값의 서버 지표와 모든 파일시스템은 하나의 트랜잭션으로 저장합니다.
중간에 저장이 실패하면 해당 수집값 전체를 롤백합니다. 정상 커밋된 뒤에만 POST가 HTTP 204를 반환합니다.
`host_id + collected_at`이 같은 지표는 중복 저장하지 않으며 동시 중복 요청도 기존 저장값을 유지합니다.
PostgreSQL 시간 정밀도에 맞춰 수집·수신 시각은 마이크로초 단위로 저장합니다.
지연 도착한 과거 지표도 이력에 저장하지만,
최신값 조회에는 서버별 가장 최근 수집 시각의 지표만 반영합니다.
수집·수신 시각은 `TIMESTAMPTZ`, 용량은 `BIGINT` 바이트로 저장합니다.

DB 지표는 기본 7일 보관합니다. 백엔드 스케줄러가 매시간 정각에 실행되며,
실행 시작 시각에서 7일보다 오래된 `collected_at` 지표를 오래된 순서로 1,000건씩 연속 삭제합니다.
각 배치는 별도 트랜잭션으로 파일시스템 지표와 서버 지표를 함께 삭제합니다.
삭제 도중 오류가 나면 해당 배치만 롤백하고 로그를 남기며, 다음 정기 실행에서 다시 시도합니다.
다른 작업이 잠근 행은 건너뛰고 다음 실행에서 처리합니다.
따라서 평상시 보관 기간은 약 7일~7일 1시간이며, 수집이 중단된 서버의 마지막 지표도 기간이 지나면 삭제됩니다.
화면에서는 최근 최대 24시간의 이력을 조회합니다.

배포 폴더 `.env`에서 `METRICS_RETENTION_ENABLED`(기본 `true`), `METRICS_RETENTION_DAYS`(기본 `7`),
`METRICS_RETENTION_BATCH_SIZE`(기본 `1000`, 허용 `1~10000`),
`METRICS_RETENTION_CRON`(기본 `"0 0 * * * *"`, UTC 기준 Spring 6필드 cron)을 설정할 수 있습니다.
변경 후 `docker compose -f compose.backend.yml up -d --no-deps backend`로 적용합니다.
삭제된 공간은 PostgreSQL autovacuum을 통해 재사용되며, 디스크 파일 크기가 즉시 줄어드는 것은 아닙니다.
`docs/schema.sql`은 엔티티 기준의 참고용 PostgreSQL DDL과 코멘트입니다. 엔티티 변경 시 함께 갱신합니다.
이 파일은 실행 리소스 밖에 있으며 JAR·Docker 이미지에 포함하지 않습니다.
`spring.sql.init.mode=never`로 SQL 파일 초기화도 비활성화했습니다. 애플리케이션 어디에서도 이 파일을 읽거나 실행하지 않습니다.

`update`는 마이그레이션 도구가 아닙니다. 기존 컬럼 이름 변경·삭제, 데이터 변환,
기존 CHECK·외래키 변경과 코멘트 갱신을 모두 보장하지 않으므로 실제 DB에 반영됐는지 확인해야 합니다.
기존 `schema.sql`로 생성된 DB의 제약조건·기본값은 자동으로 재작성되지 않을 수 있습니다.

DB에 접속한 상태에서 저장 여부를 확인할 수 있습니다.

```sql
SELECT id, host_id, collected_at, received_at, cpu_used_percent
FROM server_metrics
ORDER BY collected_at DESC
LIMIT 10;

SELECT f.*
FROM filesystem_metrics f
JOIN server_metrics s ON s.id = f.metric_id
ORDER BY s.collected_at DESC, f.position
LIMIT 10;
```

## API와 전송 동작

- `GET /api/health`: 백엔드·DB 연결 상태 확인
- `POST /api/metrics`: 수집 JSON 수신. 정상 수신은 HTTP 204, 필수값 누락·잘못된 값은 HTTP 400
- `GET /api/metrics/latest`: 모든 서버의 최신값 목록. 각 항목에 `metrics`와 서버 수신 시각 `received_at` 포함
- `GET /api/metrics/history/{hostId}?minutes=5`: 서버별 수집 시각 오름차순 이력. 구간은 1·5·10·30·60·180·360·720·1440분만 허용하며 기본 5분, 데이터가 없으면 `[]`
- `GET /api/metrics/latest/{hostId}`: 특정 서버의 최신값. 기록이 없으면 HTTP 404

POST 형식은 수집기 콘솔에 출력하는 JSON과 같습니다. 시간은 UTC, 용량은 바이트, 사용률은 0~100입니다.
모든 수집 시점의 데이터를 DB에 저장하고 같은 시각의 중복 전송은 무시합니다.
최신값은 `collected_at` 기준으로 조회하므로 오래된 데이터가 최신값을 덮어쓰지 않습니다.
호스트 이름을 식별자로 사용하므로 이후 서버를 추가할 때 호스트 이름이 서로 달라야 합니다.
화면에서는 `collected_at`과 `received_at`으로 수집·수신 시점을 확인할 수 있습니다.

전송 제한 시간은 3초입니다. 실패한 샘플은 오류로 기록하고 다음 주기의 새 지표를 전송합니다.
실패 샘플을 재전송하는 기능은 없습니다. 수집기는 별도 로그 파일을 생성하지 않습니다.
독립 실행 시 `METRICS_API_URL`을 지정하지 않으면 기존처럼 콘솔 출력만 수행합니다.
백엔드 재시작 후에도 DB에 저장된 지표를 조회합니다. DB 저장 실패 시 메모리로 대체하지 않습니다.
현재 백엔드에는 인증 기능이 없습니다. 모든 수집기의 HTTPS 지표 전송은 NPM을 경유합니다.
추가 서버의 원격 수집기는 아래 Jenkins SSH 배포로 실행합니다.

## B서버 수집기 SSH 배포

`collector/Jenkinsfile`는 A서버 수집기 배포 후 B서버(`168.107.17.252:22`)에도 배포합니다.
B서버 배포 경로는 `/home/ubuntu/docker/projects/infra-monitor`입니다.
소스 전체를 복사하거나 B서버에서 빌드하지 않고, A서버에서 완성한 이미지와 Compose만 전달합니다.

사전 조건:

- Jenkins 플러그인: SSH Pipeline Steps (`ssh-steps`)
- Jenkins Credentials: `prod-db-01`, Username with password 유형, B서버 `ubuntu` 계정과 비밀번호
- B서버: Docker·Compose 설치, SSH 계정의 Docker 실행·배포 폴더 쓰기 권한
- A/B서버: 같은 Docker CPU 아키텍처 필요, 빌드 전에 비교하고 다르면 중단
- B서버에서 `https://infra.134.185.112.165.nip.io/api/metrics`로 접근 가능

배포 순서:

1. 커밋 ID 태그와 `latest` 태그로 수집기 이미지를 한 번 빌드합니다.
2. 기존 A서버 수집기를 교체합니다. A서버 백엔드는 교체하지 않습니다.
3. 이미지를 `docker save`로 파일에 내보냅니다.
4. `deploy/compose.collector.yml`의 `COLLECTOR_IMAGE`를 이번 커밋의 이미지 이름으로 치환해
   `compose.collector.yml`을 생성해 A서버 배포에도 사용합니다. B서버에 별도의 `.env` 파일을 만들지 않습니다.
5. SSH 플러그인으로 두 파일을 B서버의 `/tmp` 임시 폴더에 전송합니다.
   파일 전송이 끝난 뒤 `docker load`를 실행하며, 이미지 등록 완료까지 기다립니다.
   Compose는 배포 루트의 `compose.collector.yml`로 복사해 실행합니다.
6. Compose 설정 검사 후 `--no-deps --no-build --pull never --force-recreate collector`로 수집기만 생성·교체합니다.
7. 컨테이너 상태를 출력합니다. 원격 배포 명령이 끝나면 B서버 임시 폴더를 정리합니다.
   Jenkins 작업 공간의 전송 파일은 성공·실패와 관계없이 정리합니다.

`deploy/compose.collector.yml`은 A·B서버 공통 실행용이며 `build` 설정이 없습니다.
B서버의 기본 프로젝트 이름은 `infra-monitor-collector`입니다. 로그 파일용 볼륨은 사용하지 않습니다.
전송 목적지는 Compose에 HTTPS 주소로 직접 지정합니다.
수집 간격은 기본 10초이며 환경변수 `COLLECTION_INTERVAL_SECONDS`로 변경할 수 있습니다.
수동으로 원본 Compose를 사용할 때는 필수 환경변수 `COLLECTOR_IMAGE`에 로드한 이미지 태그를 지정합니다.
Jenkins가 만든 버전별 Compose에는 이미지 태그가 직접 기록되므로 추가 설정 없이 실행할 수 있습니다.

B서버 배포 단계 전체 제한 시간은 20분이고 SSH 연결·소켓 제한 시간은 60초입니다.
명령·전송 실패 시 작업은 실패하며 다음 교체 명령을 진행하지 않습니다.
B서버 배포 실패 시 이미 완료한 A서버 배포는 자동으로 되돌리지 않습니다.
이전 수집기 이미지는 교체 명령 성공 후 정리합니다. 배포 폴더에는 새 버전의 Compose만 복사하며 기존 `releases/`는 건드리지 않습니다.
현재 SSH 접속은 확인 작업과 동일하게 `allowAnyHosts: true`를 사용해 호스트 키 검증을 생략합니다.

현재 성공 판정은 컨테이너 시작과 `ps` 명령 완료까지입니다.
배포 후 모니터링 화면에서 `prod-db-01`의 새 지표 수신도 확인합니다.
서버 식별자는 `/etc/hostname`이므로 A서버와 달라야 합니다.
이미지 복구는 지원하지 않고 새 이미지를 빌드·전송해 교체하는 방식으로 운영합니다.

## 수집기 콘솔 출력

수집 지표는 표준 출력, 시작·수집·전송 오류는 표준 오류로 출력합니다.
별도 로그 파일을 만들지 않으며 `COLLECTOR_LOG_DIR`, `LOG_MAX_BYTES` 설정은 사용하지 않습니다.
콘솔 출력은 다음 명령으로 확인합니다.

```bash
docker compose -p infra-monitor -f compose.collector.yml logs -f --tail=10 collector
```

Docker가 보관하는 컨테이너 로그에는 Docker 데몬의 로그 설정이 적용됩니다.

## Jenkins 없이 직접 실행할 경우

대상 Linux 서버에 전체 소스를 내려받은 뒤 실행합니다.
ARM64 서버에서는 해당 아키텍처 이미지를 자동으로 사용합니다.
Windows Docker Desktop은 A서버 지표 검증에 사용할 수 없습니다.

```bash
docker build -t infra-monitor-collector:latest ./collector
docker build -t infra-monitor-backend:latest ./backend
# 위 PostgreSQL 설정 절차에 따라 .env 준비
docker compose --project-directory . -f deploy/compose.backend.yml up -d backend
COLLECTOR_IMAGE=infra-monitor-collector:latest docker compose --project-directory . -p infra-monitor -f deploy/compose.collector.yml up -d collector
COLLECTOR_IMAGE=infra-monitor-collector:latest docker compose --project-directory . -p infra-monitor -f deploy/compose.collector.yml logs -f --tail=10 collector
```

백엔드만 로컬에서 개발할 때는 JDK 25를 준비합니다. 기본 DB 접속값은 `application.properties`를 사용합니다.
다른 DB 주소·계정으로 검증할 때는 실행 터미널이나 IDE에서 `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`로 덮어쓸 수 있습니다.
Compose의 `.env`는 `bootRun`이 자동으로 읽지 않습니다.
기본 포트는 8080이므로 사용 중인 포트가 있다면 아래처럼 다른 포트를 지정합니다.

```bash
cd backend
# Linux에서는 필요 시 chmod +x gradlew
./gradlew bootJar
./gradlew bootRun --args='--server.port=18080'
```

Windows에서는 `gradlew.bat`를 사용합니다.

## 수집 기준

- CPU: 호스트 `/proc/stat`의 전체 CPU 카운터를 구간별 비교합니다. idle과 iowait를 비사용 시간으로 계산하며, 전체 CPU 합산 기준 0~100%입니다.
- 메모리: 호스트 `/proc/meminfo`의 `MemTotal - MemAvailable`을 사용량으로 계산합니다.
- 파일시스템: 호스트 `/`를 `/host/root`에 마운트하고 `statvfs`로 용량을 조회합니다. 하위 폴더를 순회하지 않으며, 별도 파일시스템인 `/boot` 등은 집계하지 않습니다.
- 파일시스템 사용률: `사용량 / (사용량 + 가용량)`입니다. 예약 블록을 제외하며 `df`와 반올림 방식 때문에 소수점 차이가 날 수 있습니다.
- 용량은 바이트, 사용률은 퍼센트, 수집 시각은 UTC로 출력합니다. `host_id`는 호스트 `/etc/hostname`에서 읽습니다.

호스트 `/proc`와 `/`는 읽기 전용으로 마운트합니다. 호스트 PID·네트워크 모드나 privileged 권한은 사용하지 않습니다.
외부 포트와 CPU·메모리 제한은 설정하지 않았습니다.
수집 오류는 표준 오류로 출력하고 다음 주기에 다시 시도합니다.

## A서버 검증

```bash
free -b
df -B1 /
vmstat 10
```

JSON의 메모리 전체·가용량을 `free -b`와, 파일시스템 용량을 `df -B1 /`와 비교합니다.
CPU는 `vmstat 10`의 첫 행(부팅 이후 평균)을 제외하고, 이후 행의 `100 - id - wa`와 비교합니다.
수집 시점이 달라 사용량은 조금 차이 날 수 있습니다.

기준 문서: [Linux /proc](https://www.kernel.org/doc/html/latest/filesystems/proc.html),
[Docker Compose 서비스 설정](https://docs.docker.com/reference/compose-file/services/).
DB 초기화: [Spring Boot 공식 문서](https://docs.spring.io/spring-boot/how-to/data-initialization.html).

## 개발 구조와 검증

[아키텍처](docs/architecture.md)와 [코드 컨벤션](docs/conventions.md)을 기준으로 개발합니다.
기존 코드도 같은 규칙으로 리팩터링합니다.

검증은 [코드 컨벤션의 검증 명령](docs/conventions.md#검증-명령)을 참고합니다.
변경한 영역의 빌드 또는 문법 검사만 수행합니다.
