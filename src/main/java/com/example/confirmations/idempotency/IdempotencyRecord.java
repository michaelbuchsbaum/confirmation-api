package com.example.confirmations.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Remembers which confirmation an Idempotency-Key created, and a hash of the request body,
 * so a retry returns the original result instead of creating a duplicate.
 * Unique per counterparty, so two banks using the same key can't collide.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"counterparty", "idempotencyKey"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyRecord {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, length = 20)
    private String counterparty;

    @Column(nullable = false, length = 100)
    private String idempotencyKey;

    /** SHA-256 of the request body, as 64 hex characters. */
    @Column(nullable = false, length = 64)
    private String requestHash;

    @Column(nullable = false)
    private UUID confirmationId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public IdempotencyRecord(String counterparty, String idempotencyKey,
                             String requestHash, UUID confirmationId) {
        this.counterparty = counterparty;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.confirmationId = confirmationId;
    }
}
