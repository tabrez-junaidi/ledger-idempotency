package com.example.ledger;

public record Posting(long id, String reference, boolean replayed) {
    Posting asReplay() {
        return new Posting(id, reference, true);
    }
}
