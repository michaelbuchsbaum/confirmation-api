package com.example.confirmations.domain;

import java.util.UUID;

/**
 * No confirmation with this ID belongs to the caller. Mapped to 404 Not Found.
 * The same error is used when the ID exists but belongs to another bank, so a bank
 * can't find out which IDs exist.
 */
public class ConfirmationNotFoundException extends RuntimeException {

    public ConfirmationNotFoundException(UUID id) {
        super("No confirmation " + id);
    }
}
