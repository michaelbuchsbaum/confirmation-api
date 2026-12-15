package com.example.confirmations.api;

import com.example.confirmations.domain.Confirmation;
import com.example.confirmations.domain.ConfirmationStatus;
import com.example.confirmations.domain.Side;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** What the API returns for one confirmation. The internal version field is deliberately left out. */
public record ConfirmationResponse(
        UUID id,
        String tradeRef,
        String counterparty,
        LocalDate tradeDate,
        LocalDate valueDate,
        String currencyPair,
        Side side,
        BigDecimal notional,
        BigDecimal rate,
        String settlementAccount,
        ConfirmationStatus status,
        Instant createdAt,
        Instant updatedAt) {

    static ConfirmationResponse from(Confirmation c) {
        return new ConfirmationResponse(c.getId(), c.getTradeRef(), c.getCounterparty(),
                c.getTradeDate(), c.getValueDate(), c.getCurrencyPair(), c.getSide(),
                c.getNotional(), c.getRate(), c.getSettlementAccount(), c.getStatus(),
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
