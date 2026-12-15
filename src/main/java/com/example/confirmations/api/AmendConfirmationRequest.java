package com.example.confirmations.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body of PATCH /api/v1/confirmations/{id}. Every field is optional:
 * only the fields present are changed. Trade identity fields can't be amended.
 */
@Schema(description = "Fields to correct. Omit a field to leave it unchanged.")
public record AmendConfirmationRequest(

        @Schema(example = "5250000.00")
        @Positive @Digits(integer = 17, fraction = 2)
        BigDecimal notional,

        @Schema(example = "1.08500")
        @Positive @Digits(integer = 10, fraction = 8)
        BigDecimal rate,

        @Schema(example = "2026-12-17")
        LocalDate valueDate,

        @Schema(example = "BKA-NOSTRO-USD-009")
        @Size(min = 1, max = 34)
        String settlementAccount) {

    @JsonIgnore
    @AssertTrue(message = "at least one field must be provided")
    public boolean isNotEmpty() {
        return notional != null || rate != null || valueDate != null || settlementAccount != null;
    }
}
