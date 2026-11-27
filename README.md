# Event Ticketing API

A Spring Boot backend where **organizers** publish events with seats and **customers** hold a seat for 10 minutes, then pay for it. The interesting part is what happens under pressure: two people grabbing the last seat, a double-clicked "Pay" button, a card that declines half-way through checkout.

[![CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)

**Live demo:** <https://event-ticketing-269l.onrender.com> &nbsp;·&nbsp; **Swagger UI:** <https://event-ticketing-269l.onrender.com/swagger-ui.html>

> Hosted on Render's free tier: the first request after a quiet period can take up to a minute while the instance wakes up.

## The problems this project solves

| Problem | How it is solved | Proven by |
|---|---|---|
| Two customers book the last seat at the same instant | Atomic compare-and-set (`UPDATE ... WHERE status = 'AVAILABLE'`), backed by a partial unique index | `DoubleBookingConcurrencyTest` (20 threads, repeated 5x) |
| A seat is reserved during checkout, then must be released | 10-minute holds, a `@Scheduled` sweeper plus lazy release on access | `HoldExpiryTest`, `HoldExpirySchedulerTest` (controllable clock) |
| Booking, payment and confirmation must succeed or fail together | One transaction around every checkout step | `declinedPaymentRollsEverythingBack` |
| Double-clicked "Pay" must not charge twice | `Idempotency-Key` header, enforced by a unique constraint | `doubleClickWithSameKeyChargesOnlyOnce`, concurrent-duplicate tests |
| Organizers and customers can do different things | JWT + role checks + per-event ownership | `EventIntegrationTest`, `CheckoutIntegrationTest` |

## Run it

Requires Docker.

```bash
docker compose up --build
```

API on <http://localhost:8080>, Swagger UI at <http://localhost:8080/swagger-ui.html>.

### Try the whole flow (curl)

```bash
B=localhost:8080/api/v1; J='Content-Type: application/json'
tok() { curl -s -X POST $B/auth/register -H "$J" -d "{\"email\":\"$1\",\"password\":\"password123\",\"role\":\"$2\"}" | jq -r .accessToken; }

ORG=$(tok organizer@example.com ORGANIZER)
CUS=$(tok customer@example.com CUSTOMER)

EV=$(curl -s -X POST $B/events -H "$J" -H "Authorization: Bearer $ORG" \
  -d '{"name":"Rock Night","venue":"Arena","startsAt":"2030-01-01T20:00:00Z"}' | jq -r .id)
SEAT=$(curl -s -X POST $B/events/$EV/seats -H "$J" -H "Authorization: Bearer $ORG" \
  -d '{"prefix":"A","count":10,"price":42.50}' | jq -r '.[0].id')

HOLD=$(curl -s -X POST $B/events/$EV/holds -H "$J" -H "Authorization: Bearer $CUS" \
  -d "{\"seatId\":$SEAT}" | jq -r .id)

# Pay. Run it twice: the second call returns the same booking and does not charge again.
curl -si -X POST $B/holds/$HOLD/pay -H "$J" -H "Authorization: Bearer $CUS" \
  -H "Idempotency-Key: order-123" -d '{"paymentToken":"tok_visa"}'
```

Payment token `tok_visa` succeeds; `tok_decline` simulates a declined card (HTTP 402, everything rolled back).

### Tests

```bash
./mvnw verify
```

Needs Docker running: integration tests start a real PostgreSQL with Testcontainers. CI runs the same command on every push.

### Local development without Docker for the app

Start a database, then run the app from your IDE or with Maven:

```bash
docker run -d --name ticketing-db -p 5432:5432 \
  -e POSTGRES_DB=ticketing -e POSTGRES_USER=ticketing -e POSTGRES_PASSWORD=ticketing postgres:16-alpine
./mvnw spring-boot:run
```

Config comes from environment variables, all optional locally:

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` or `DB_HOST`/`DB_PORT`/`DB_NAME` | `localhost:5432/ticketing` | Database location |
| `DB_USER` / `DB_PASSWORD` | `ticketing` / `ticketing` | Database credentials |
| `JWT_SECRET` | dev-only value | HS256 signing key, **at least 32 bytes**. Always set it for real deployments |
| `PORT` | `8080` | HTTP port |

## API overview

| Method & path | Who | What |
|---|---|---|
| `POST /api/v1/auth/register`, `/login` | anyone | Get a JWT |
| `GET /api/v1/users/me` | signed in | Current user |
| `POST /api/v1/events` | organizer | Create an event |
| `GET /api/v1/events?q=&page=&size=` | signed in | Search events (paginated) |
| `POST /api/v1/events/{id}/seats` | owning organizer | Create seats (`A1..An`) |
| `GET /api/v1/events/{id}/seats?status=` | signed in | List seats (paginated) |
| `POST /api/v1/events/{id}/holds` | customer | Hold a seat for 10 minutes |
| `DELETE /api/v1/holds/{id}` | hold owner | Release a hold |
| `POST /api/v1/holds/{id}/pay` | hold owner | Pay + confirm. Needs `Idempotency-Key` |
| `GET /api/v1/bookings/me` | customer | My bookings (paginated) |

Errors are always [RFC 7807](https://datatracker.ietf.org/doc/html/rfc7807) problem documents (`type`, `title`, `status`, `detail`, plus an `errors` map for validation failures).

## Architecture

A single deployable application (a modular monolith), organized by feature rather than by layer.

```mermaid
flowchart LR
    Client([Client / Swagger UI]) -->|HTTP + JWT| Sec[Spring Security<br/>JWT filter, roles]
    Sec --> Ctl[Controllers<br/>validation, DTOs]
    Ctl --> Svc[Services<br/>transactions, rules]
    Svc --> Repo[Spring Data JPA<br/>repositories]
    Repo --> DB[(PostgreSQL<br/>Flyway migrations)]
    Sched[Hold expiry sweeper<br/>@Scheduled] --> Svc
    Svc --> GW[PaymentGateway<br/>mock implementation]
    Ctl -.->|errors| EH[GlobalExceptionHandler<br/>RFC 7807]
```

Packages under `com.java.eventticketingspring`: `auth`, `user`, `event`, `seat`, `hold`, `booking`, `payment`, `common`. Each feature package holds its entity, repository, service, controller, DTO records and a MapStruct mapper.

Boilerplate is kept out of the way on purpose: **Lombok** generates getters, constructors and loggers (`@Getter`, `@RequiredArgsConstructor`, `@Slf4j`); **MapStruct** generates the entity-to-DTO mappers at compile time (no reflection, and a missing field is a compile error rather than a runtime surprise); a `@CurrentUserId` annotation injects the authenticated user's id into controllers; and expected failures extend one `ApiException`, so the exception handler needs no new code for a new error type.

### Data model

```mermaid
erDiagram
    USERS ||--o{ EVENTS : organizes
    EVENTS ||--o{ SEATS : has
    SEATS ||--o{ SEAT_HOLDS : "held by"
    USERS ||--o{ SEAT_HOLDS : makes
    USERS ||--o{ BOOKINGS : owns
    BOOKINGS ||--|{ BOOKING_SEATS : contains
    SEATS ||--o| BOOKING_SEATS : "booked as"
    SEAT_HOLDS ||--o| PAYMENTS : "paid by"
    BOOKINGS ||--o| PAYMENTS : "confirmed by"
```

Schema changes are Flyway migrations (`src/main/resources/db/migration`). Hibernate runs with `ddl-auto=validate`, so it never changes the schema.

### Booking lifecycle

```mermaid
stateDiagram-v2
    [*] --> AVAILABLE
    AVAILABLE --> HELD: customer holds (atomic claim)
    HELD --> AVAILABLE: released / expired
    HELD --> BOOKED: payment succeeds
    BOOKED --> [*]
```

## Design decisions

**Preventing double-booking: an atomic update, not read-then-write.**
Holding a seat runs one statement: `UPDATE seats SET status='HELD' WHERE id=? AND status='AVAILABLE'`. PostgreSQL locks the row, so of N simultaneous callers exactly one updates a row; the others wait, re-check the condition, and update zero rows (HTTP 409). There is no window between "check" and "write" to race through. I chose this over alternatives:
- *Optimistic locking (`@Version`)* works, but losers fail with an exception and need retry logic. The seats have a `version` column and it is bumped on each transition, but the conditional update is what provides the guarantee.
- *Pessimistic locking (`SELECT ... FOR UPDATE`)* also works but holds a lock across more application code and round trips.

**Defense in depth.** A partial unique index (`UNIQUE (seat_id) WHERE status = 'ACTIVE'`) means the database itself refuses a second active hold on a seat, and `booking_seats.seat_id` is unique so a seat can't be in two bookings. If application logic ever had a bug, the constraints would still hold. A test inserts a duplicate hold with raw SQL to prove it.

**Hold expiry: sweeper plus lazy release.** A scheduled job flips overdue holds to `EXPIRED` and frees their seats in one transaction. A sweeper alone would leave a seat blocked for up to one interval after expiry, so `hold()` also expires that seat's stale hold on the spot. Both paths use the same status-guarded SQL, so they can't conflict with a payment that lands at the same moment: whichever statement reaches the hold row first wins.

**Idempotent payments: claim the key first.** `POST /holds/{id}/pay` requires an `Idempotency-Key`. The first thing the transaction does is insert a payment row under `UNIQUE (user_id, idempotency_key)`. A concurrent duplicate blocks on that index until the first request commits, then fails and is turned into a replay of the stored result (same body, plus `Idempotent-Replayed: true`). Because the key is claimed before any work is done, duplicates can never both reach the charge. `UNIQUE (hold_id)` also stops a *different* key from paying for an already-paid hold.

**One transaction per checkout.** Claim key, convert hold, book seat, create booking, charge: all in one transaction, so a declined card leaves nothing behind (and the same key can be retried with a working card). The charge runs last, after the other writes, which makes the rollback test meaningful.

**Controllable time.** Everything time-dependent reads an injected `Clock`. Tests swap in a `MutableClock`, so "11 minutes later" takes microseconds instead of a sleep.

**Why a modular monolith.** One deployable unit with clear feature boundaries is easier to reason about, test with real transactions, and run, than a set of services. The seat claim and the payment must be atomic with each other, and that is trivial in one database transaction and painful across service boundaries.

**JWT with Spring's resource-server support.** Stateless tokens (HS256) carry the user id and a `role` claim, mapped to `ROLE_ORGANIZER` / `ROLE_CUSTOMER`. Method security (`@PreAuthorize`) guards role-specific endpoints, and services enforce ownership (an organizer can only manage their own events; a customer can only release or pay their own holds). Login returns the same error for an unknown email and a wrong password, to avoid revealing which emails are registered.

**Consistent errors.** One `@RestControllerAdvice` maps domain exceptions, validation errors, constraint violations and lost races to problem documents with the right status. Unexpected exceptions return a generic 500 and are logged, never leaked.

## Testing strategy

- **Integration tests on real PostgreSQL** (Testcontainers, real Flyway migrations, no H2). They exercise the full HTTP stack with MockMvc.
- **Concurrency tests** release many threads at once through a latch: 20 customers on one seat, 8 duplicate payment requests with the same key, 8 payments with different keys for one hold.
- **Rollback tests** assert that a declined payment leaves no booking, no payment row, an active hold and a held seat.
- **Time-based tests** use a controllable clock; one test runs the real scheduler with a short interval.
- **Handler tests** check the error mapping in isolation.

## Known limitations and next steps

- **Self-chosen role at registration.** Anyone can register as an organizer. Fine for a demo; a real system would have an approval flow.
- **Payment call inside the DB transaction.** If the commit failed *after* a successful real charge, the customer would be charged without a booking. A real provider integration would use an outbox/reconciliation job and pass the idempotency key to the provider (the key is already forwarded to the gateway).
- **Sweeper on multiple instances.** The sweep is safe to run concurrently (atomic SQL), but every instance runs it. At scale, use ShedLock or a database advisory lock.
- **No refresh tokens or token revocation.** Access tokens live for 60 minutes.
- **Single-seat holds.** A hold covers one seat; the booking model already supports several seats.
- **No rate limiting** on auth or hold endpoints.

## Deployment (Render)

`render.yaml` is a Render Blueprint: **New + > Blueprint**, pick this repo, and Render creates a Postgres database and a Docker web service wired together, with a random `JWT_SECRET`. The health check is `/actuator/health`. On Render's free tier the service sleeps when idle (first request is slow) and the free database expires after a limited period, so treat it as a demo environment.

## Tech stack

Java 21 · Spring Boot 4 · Spring Security (JWT) · Spring Data JPA / Hibernate · PostgreSQL 16 · Flyway · Lombok · MapStruct · springdoc OpenAPI · JUnit 5 · Testcontainers · Docker Compose · GitHub Actions
