package com.example.confirmations.error;

import com.example.confirmations.domain.ConfirmationNotFoundException;
import com.example.confirmations.domain.InvalidStateException;
import com.example.confirmations.idempotency.IdempotencyKeyMismatchException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Turns every error into a Problem Details (RFC 9457) response.
 * Extending ResponseEntityExceptionHandler covers Spring MVC's own errors too
 * (malformed JSON, missing header, wrong parameter type), so all errors look the same.
 * Status codes come only from our own exception types, never from library exceptions.
 */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String TYPE_BASE = "https://example.com/problems/";

    @ExceptionHandler(ConfirmationNotFoundException.class)
    ProblemDetail notFound(ConfirmationNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Confirmation not found", ex.getMessage());
    }

    @ExceptionHandler(InvalidStateException.class)
    ProblemDetail invalidState(InvalidStateException ex) {
        return problem(HttpStatus.CONFLICT, "invalid-state", "Confirmation is in the wrong state", ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail duplicate(DataIntegrityViolationException ex) {
        // The database message contains SQL and table names, so it's logged, not returned.
        log.info("Constraint violation: {}", ex.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "duplicate", "Duplicate confirmation",
                "A confirmation with this trade reference or Idempotency-Key already exists");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concurrentUpdate(OptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, "concurrent-update", "Concurrent update",
                "The confirmation was changed by another request; read it again and retry");
    }

    @ExceptionHandler(IdempotencyKeyMismatchException.class)
    ProblemDetail keyMismatch(IdempotencyKeyMismatchException ex) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "idempotency-key-mismatch",
                "Idempotency-Key reused", ex.getMessage());
    }

    /** Thrown by the entity for rules that Bean Validation didn't already catch. */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badArgument(IllegalArgumentException ex) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", ex.getMessage());
    }

    /** e.g. ?sort=nonexistentField */
    @ExceptionHandler(PropertyReferenceException.class)
    ProblemDetail badSort(PropertyReferenceException ex) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-sort", "Invalid sort property", ex.getMessage());
    }

    /** Body validation failures: list each field and what's wrong with it. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "validation", "Validation failed",
                "One or more fields are invalid");
        List<Map<String, String>> errors = ex.getBindingResult().getAllErrors().stream()
                .map(error -> Map.of(
                        "field", error instanceof org.springframework.validation.FieldError fe
                                ? fe.getField() : error.getObjectName(),
                        "message", String.valueOf(error.getDefaultMessage())))
                .toList();
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(TYPE_BASE + type));
        problem.setTitle(title);
        return problem;
    }
}
