package com.example.ledger;

/** Same Idempotency-Key sent again with a different body. */
public class KeyReusedException extends RuntimeException {
    public KeyReusedException(String key) {
        super("Idempotency-Key " + key + " was already used for a different request");
    }
}
