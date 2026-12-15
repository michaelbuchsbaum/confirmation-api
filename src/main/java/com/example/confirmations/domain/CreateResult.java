package com.example.confirmations.domain;

/**
 * Outcome of a create request.
 * replayed = true means the Idempotency-Key was seen before with the same body,
 * so the original confirmation is returned and nothing new was created.
 */
public record CreateResult(Confirmation confirmation, boolean replayed) {
}
