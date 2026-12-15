package com.example.confirmations.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One bank's confirmation of an FX trade.
 * There are no setters: the constructor creates a valid confirmation, and amend() and cancel()
 * are the only ways to change one, so the status rules can't be bypassed.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"counterparty", "tradeRef"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // for JPA only
public class Confirmation {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, length = 50)
    private String tradeRef;

    /** Always taken from the caller's access token, never from the request body. */
    @Column(nullable = false, length = 20)
    private String counterparty;

    @Column(nullable = false)
    private LocalDate tradeDate;

    @Column(nullable = false)
    private LocalDate valueDate;

    @Column(nullable = false, length = 6)
    private String currencyPair;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private Side side;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal notional;

    @Column(nullable = false, precision = 18, scale = 8)
    private BigDecimal rate;

    @Column(nullable = false, length = 34)
    private String settlementAccount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ConfirmationStatus status;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    /** Optimistic locking: two concurrent updates can't silently overwrite each other. Never returned to clients. */
    @Version
    private long version;

    public Confirmation(String tradeRef, String counterparty, LocalDate tradeDate,
                        LocalDate valueDate, String currencyPair, Side side,
                        BigDecimal notional, BigDecimal rate, String settlementAccount) {
        if (valueDate.isBefore(tradeDate)) {
            throw new IllegalArgumentException("valueDate must not be before tradeDate");
        }
        this.tradeRef = tradeRef;
        this.counterparty = counterparty;
        this.tradeDate = tradeDate;
        this.valueDate = valueDate;
        this.currencyPair = currencyPair;
        this.side = side;
        this.notional = notional;
        this.rate = rate;
        this.settlementAccount = settlementAccount;
        this.status = ConfirmationStatus.RECEIVED;
    }

    /** PATCH semantics: only non-null values change. Allowed only while RECEIVED. */
    public void amend(BigDecimal notional, BigDecimal rate,
                      LocalDate valueDate, String settlementAccount) {
        if (status != ConfirmationStatus.RECEIVED) {
            throw new InvalidStateException("Only RECEIVED confirmations can be amended; this one is " + status);
        }
        if (valueDate != null && valueDate.isBefore(tradeDate)) {
            throw new IllegalArgumentException("valueDate must not be before tradeDate");
        }
        if (notional != null) {
            this.notional = notional;
        }
        if (rate != null) {
            this.rate = rate;
        }
        if (valueDate != null) {
            this.valueDate = valueDate;
        }
        if (settlementAccount != null) {
            this.settlementAccount = settlementAccount;
        }
    }

    public void cancel() {
        if (status == ConfirmationStatus.CANCELLED) {
            throw new InvalidStateException("Confirmation is already cancelled");
        }
        this.status = ConfirmationStatus.CANCELLED;
    }
}
