/**
 * Idempotency keys for POST /confirmations.
 *
 * TODO (Week 1, Thursday):
 *  - IdempotencyRecord entity: key, counterparty, requestHash, responseStatus, responseBody, createdAt.
 *  - Same key + same body  -> return the stored response, create nothing new.
 *  - Same key + different body -> 422.
 *  - Keep records for 24 hours.
 */
package com.example.confirmations.idempotency;
