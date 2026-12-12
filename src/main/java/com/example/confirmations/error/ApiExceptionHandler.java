package com.example.confirmations.error;

import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns every error into a Problem Details (RFC 9457) response.
 *
 * TODO (Week 1, Wednesday): add @ExceptionHandler methods returning ProblemDetail for:
 *  - validation failures (MethodArgumentNotValidException) -> 400
 *  - not found (your own exception)                          -> 404
 *  - conflicts: duplicate tradeRef, wrong status, optimistic-lock clash -> 409
 *  - idempotency key reused with a different body            -> 422
 */
@RestControllerAdvice
public class ApiExceptionHandler {
}
