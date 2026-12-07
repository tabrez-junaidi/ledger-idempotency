# ledger-idempotency

A small Spring Boot service that writes double-entry postings and handles client retries with an `Idempotency-Key` header, so the same request sent twice (or eight times at once) creates exactly one posting.

Why: the classic way to get duplicate entries in a ledger is "check if it exists, then insert" without a unique constraint behind it. Two retries arrive within a few milliseconds, both see nothing, both insert. I ran into a version of this in a past job and rebuilt the pattern here from scratch as a reference for myself.

## What it does

- `POST /postings` with an `Idempotency-Key` header and a body like
  `{"debitAccount":"cash","creditAccount":"sales","amountPaise":11800,"reference":"INV-1001"}`
  - first time: 201, posting created (two ledger lines, one positive and one negative)
  - same key, same body: 200 with `Idempotent-Replayed: true`, nothing new written
  - same key, different body: 422
- `GET /accounts/{account}/balance` sums the ledger lines for an account

The unique constraint on `postings.idempotency_key` does the real work. The service reads first only to avoid a pointless insert on ordinary retries; when two requests race, the loser gets a `DuplicateKeyException`, its transaction rolls back, and it returns the winner's posting.

Amounts are stored as whole paise in a `BIGINT`. No floats anywhere near money.

## Running

Needs Java 17 and Maven.

```
mvn test
mvn spring-boot:run
```

By default it uses in-memory H2 in PostgreSQL mode. For a real Postgres, create a `ledger` database and run with `-Dspring-boot.run.profiles=pg`.

```
curl -i -X POST localhost:8080/postings \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: 7f1c2d' \
  -d '{"debitAccount":"cash","creditAccount":"sales","amountPaise":11800,"reference":"INV-1001"}'
```

## Limits

- Keys never expire. A real system would keep them for a fixed window (24 hours is common) and clean up.
- The stored response is rebuilt from the posting row instead of caching the exact response body.
