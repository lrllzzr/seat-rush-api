# Seat Rush API

동시에 같은 좌석을 노려도 **정확히 한 명만 예매에 성공**하도록 만든 좌석 예매 백엔드입니다.
Redis로 좌석을 5분간 임시 선점(hold)하고, 결제 확정은 DB에서 원자적으로 처리합니다.

> 프론트엔드: [seat-rush-web](https://github.com/lrllzzr/seat-rush-web)

## 핵심 설계

### 1. 두 단계 예매: 선점(Redis) → 확정(DB)
```
좌석 클릭   POST /hold      Redis SET hold:seat:{eventId}:{seatId} {userId} NX EX 300
예약하기    POST /reservations   Redis 선점 확인 → DB 확정(트랜잭션) → 커밋 후 Redis 키 삭제
```
- **선점**: `SET NX EX`(`setIfAbsent` + TTL)를 한 명령으로 실행합니다. 동시에 요청이 와도 한 명만 성공하고, 점유한 채 이탈해도 5분 뒤 자동으로 풀립니다.
- **확정**: 내가 선점한 좌석만 예약할 수 있습니다. 미선점, 만료, 타인 선점이면 `409 SEAT_UNAVAILABLE`로 거절합니다.

### 2. DB에서의 중복 방지
```sql
update seat set status = 'RESERVED'
where id = ? and event_id = ? and status = 'AVAILABLE'
```
조건부 `UPDATE`가 변경한 행 수가 `0`이면 이미 팔린 좌석입니다. 락을 길게 잡지 않고도 동시 요청 중 한 건만 성공하게 합니다.

### 3. 전부 성공하거나 전부 실패
여러 좌석을 한 번에 예약할 때 하나라도 실패하면 **전체 롤백**됩니다. 좌석 id를 정렬해서 처리해 데드락 가능성을 줄였습니다.

### 4. 커밋 이후에만 Redis 선점 해제
`TransactionSynchronization.afterCommit`에서 선점 키를 지웁니다. DB가 롤백되면 선점이 유지되어 사용자가 다시 시도할 수 있습니다.

## 기술 스택
- Java 21, Spring Boot 3.5
- Spring Data JPA (Hibernate), Oracle
- Redis 7 (Spring Data Redis)
- p6spy (실행 SQL을 값이 채워진 상태로 로깅)
- JUnit 5, H2 (테스트)

## API
| Method | Path | 설명 |
|---|---|---|
| GET | `/api/events` | 공연 목록 |
| GET | `/api/events/{eventId}/seats` | 좌석 목록 |
| POST | `/api/events/{eventId}/seats/{seatId}/hold?userId=` | 좌석 선점 (이미 선점되면 `409`) |
| DELETE | `/api/events/{eventId}/seats/{seatId}/hold?userId=` | 내 선점 해제 |
| GET | `/api/events/{eventId}/myHolds?userId=` | 내 선점 목록 `[{ seatId, expiresIn }]` |
| POST | `/api/reservations` | 예매 확정 `{ eventId, userId, seatIds[] }` → `201` |
| GET | `/api/reservations?userId=` | 내 예매 내역 |
| DELETE | `/api/reservations/{id}?userId=` | 예매 취소 |

오류 응답은 `{ code, message, seatIds }` 형식이며 `SEAT_UNAVAILABLE`(409), `NOT_FOUND`(404), `BAD_REQUEST`(400)을 사용합니다.

## 테스트
동시성 시나리오를 통합 테스트로 검증합니다 (`ReservationConcurrencyTest`).

- 50개 스레드가 같은 좌석을 동시에 예약해도 **1명만 성공**, 49명은 충돌
- 일부 좌석이 실패하면 **전체 롤백**
- 선점하지 않았거나 타인이 선점한 좌석은 예약 불가

## 실행 방법
**필요한 것**: JDK 21, Oracle(`localhost:1521/XEPDB1`), Redis(`localhost:6379`)

```bash
# Redis
docker run -d --name ticketing-redis -p 6379:6379 redis:7

# DB 비밀번호는 환경변수로 전달
export DB_PASSWORD=<비밀번호>        # Windows PowerShell: $env:DB_PASSWORD="<비밀번호>"

./gradlew bootRun
```
접속 정보는 `application.yml`의 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` 환경변수로 바꿀 수 있습니다.
`ddl-auto`가 `validate`이므로 테이블(`event`, `seat`, `reservation`)은 미리 만들어져 있어야 합니다.

```bash
./gradlew test      # 로컬 Redis(6379)가 떠 있어야 합니다
```

## 로그 확인
`org.hibernate`가 아닌 **p6spy**로 SQL을 출력해 `?` 자리에 실제 값이 채워진 쿼리를 볼 수 있습니다.
요청 흐름은 `[HOLD]`, `[RESERVE]`, `[CANCEL]` 태그로 남깁니다.

## 패키지 구조
```
com.ticketing
├── common        예외 처리, Redis 선점(SeatHoldService)
├── event         공연, 선점/해제 API
├── seat          좌석, 조건부 UPDATE
└── reservation   예매 확정/취소/조회
```
