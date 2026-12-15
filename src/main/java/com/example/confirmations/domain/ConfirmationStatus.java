package com.example.confirmations.domain;

/**
 * Lifecycle of a confirmation.
 * RECEIVED: submitted, can still be amended or cancelled.
 * MATCHED / DISPUTED: set by matching (an optional extension), locked against amendment.
 * CANCELLED: withdrawn by the submitting bank.
 */
public enum ConfirmationStatus {
    RECEIVED, MATCHED, DISPUTED, CANCELLED
}
