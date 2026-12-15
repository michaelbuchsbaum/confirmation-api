package com.example.confirmations.idempotency;

/** The same Idempotency-Key was sent with a different request body: a client bug. Mapped to 422. */
public class IdempotencyKeyMismatchException extends RuntimeException {

    public IdempotencyKeyMismatchException(String message) {
        super(message);
    }
}
