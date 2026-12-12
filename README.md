# Interview Slot-Booking API

**50 simultaneous booking requests for the same interview slot produce exactly one `201 Created` and 49 `409 Conflict` responses—enforced by PostgreSQL, not Java locks.**

## Demo

Run the concurrency test suite against a local PostgreSQL `booking_test` database:

```powershell
$env:DB_PASSWORD="your_password"
.\mvnw.cmd test -Dtest=ConcurrentBookingTest
```

### What `ConcurrentBookingTest` verifies

- **`fiftyRequestsOneWinner`**: 50 virtual threads send `POST /api/slots/1/bookings` simultaneously behind a `CountDownLatch`:
  - `1` response with HTTP `201`
  - `49` responses with HTTP `409`
  - `1` row in `booking` for `slot_id = 1`
- **`fiftyRequestsEachForTwoSlotsAtOnce`**: 100 virtual threads send 50 requests for slot `1` and 50 requests for slot `2` at the same instant:
  - Slot `1`: `1` `201`, `49` `409`s, `1` row in `booking`
  - Slot `2`: `1` `201`, `49` `409`s, `1` row in `booking`

### Real output

```text
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.example.booking.ConcurrentBookingTest
...
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.472 s -- in com.example.booking.ConcurrentBookingTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

## Why it works

A naive "check whether the slot is free, then insert" flow has a race condition: two concurrent transactions can both see zero bookings before either inserts.

Instead, `BookingService` inserts directly via `JdbcClient` without checking for an existing booking first, and PostgreSQL's unique constraint (`CONSTRAINT uq_booking_slot UNIQUE (slot_id)` in `src/main/resources/schema.sql`) serializes competing inserts at the database level:

1. The first transaction to insert commits and returns `201 Created`.
2. Competing transactions block until the first commits, then fail with a unique-key violation.
3. Spring translates the SQL error into `DuplicateKeyException`, which `BookingService` maps to `SlotAlreadyBooked` (`409 Conflict` `ProblemDetail`).

No `synchronized` blocks or Java locks are used, so the guarantee holds across multiple application instances. (Temporarily dropping `uq_booking_slot` causes `ConcurrentBookingTest` to fail with multiple `201` responses.)

## Local setup

### 1. Create the PostgreSQL databases

```sql
CREATE DATABASE booking;
CREATE DATABASE booking_test;
```

### 2. Run the application

Schema creation (`src/main/resources/schema.sql`) and seed data (3 future slots in `src/main/resources/data.sql`) run automatically on startup via `spring.sql.init.mode=always`.

```powershell
$env:DB_PASSWORD="your_password"
.\mvnw.cmd spring-boot:run
```

*(Optional: set `DB_USER` if your PostgreSQL user is not `postgres`.)*

### 3. Run all tests

```powershell
$env:DB_PASSWORD="your_password"
.\mvnw.cmd test
```

## Endpoints

### `GET /api/slots`

Returns future unbooked slots ordered by `starts_at`:

```json
[
  {
    "id": 1,
    "startsAt": "2030-01-15T10:00:00Z",
    "endsAt": "2030-01-15T10:45:00Z"
  }
]
```

### `POST /api/slots/{slotId}/bookings`

Request body:

```json
{
  "candidateEmail": "alice@example.com"
}
```

Responses:
- `201 Created`: returns `bookingId`, `slotId`, `candidateEmail`
- `400 Bad Request` (`ProblemDetail`): missing or invalid `candidateEmail`
- `404 Not Found` (`ProblemDetail`): unknown `slotId`
- `409 Conflict` (`ProblemDetail`): slot already booked or slot is in the past

## Limitations and next steps

- **No authentication or authorization**: anyone can list slots and book a slot with an email address.
- **No cancellation endpoint**: once a slot is booked, it remains booked (`UNIQUE (slot_id)`). Adding cancellation later would introduce `cancelled_at` and a partial unique index `WHERE cancelled_at IS NULL`.
- **No slot management API**: slots are seeded via `data.sql`.
