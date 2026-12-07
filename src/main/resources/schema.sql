CREATE TABLE IF NOT EXISTS postings (
    id               BIGSERIAL PRIMARY KEY,
    idempotency_key  VARCHAR(100) NOT NULL UNIQUE,
    request_hash     CHAR(64)     NOT NULL,
    reference        VARCHAR(100) NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- one row per side of the entry; amounts are in paise, debit positive, credit negative
CREATE TABLE IF NOT EXISTS ledger_lines (
    id          BIGSERIAL PRIMARY KEY,
    posting_id  BIGINT       NOT NULL REFERENCES postings(id),
    account     VARCHAR(50)  NOT NULL,
    amount      BIGINT       NOT NULL
);
