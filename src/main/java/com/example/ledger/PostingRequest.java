package com.example.ledger;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record PostingRequest(
        @NotBlank String debitAccount,
        @NotBlank String creditAccount,
        @Positive long amountPaise,
        @NotBlank String reference) {

    /** Stable string used for the request hash. Field order is fixed on purpose. */
    String canonical() {
        return debitAccount + "|" + creditAccount + "|" + amountPaise + "|" + reference;
    }
}
