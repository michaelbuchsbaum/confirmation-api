package com.example.confirmations.domain;

/** The confirmation is in the wrong status for the requested action. Mapped to 409 Conflict. */
public class InvalidStateException extends RuntimeException {

    public InvalidStateException(String message) {
        super(message);
    }
}
