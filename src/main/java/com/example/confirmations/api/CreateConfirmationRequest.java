package com.example.confirmations.api;

import com.example.confirmations.domain.Side;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body of POST /api/v1/confirmations. Holds only what the caller may set:
 * id, counterparty, status and timestamps are set by the API.
 */
@Schema(description = "A new trade confirmation")
public record CreateConfirmationRequest(

        @Schema(example = "BKA-2026-000101")
        @NotBlank @Size(max = 50)
        String tradeRef,

        @Schema(example = "2026-12-14")
        @NotNull
        LocalDate tradeDate,

        @Schema(example = "2026-12-16")
        @NotNull
        LocalDate valueDate,

        @Schema(example = "EURUSD", description = "Six capital letters: base then quote currency")
        @NotNull @Pattern(regexp = "^[A-Z]{6}$", message = "must be six capital letters, e.g. EURUSD")
        String currencyPair,

        @Schema(example = "BUY")
        @NotNull
        Side side,

        @Schema(example = "5000000.00")
        @NotNull @Positive @Digits(integer = 17, fraction = 2)
        BigDecimal notional,

        @Schema(example = "1.08425")
        @NotNull @Positive @Digits(integer = 10, fraction = 8)
        BigDecimal rate,

        @Schema(example = "BKA-NOSTRO-USD-001")
        @NotBlank @Size(max = 34)
        String settlementAccount) {

    /** Cross-field rule. Bean Validation reports it under the name "valueDateOnOrAfterTradeDate". */
    @JsonIgnore
    @AssertTrue(message = "valueDate must not be before tradeDate")
    public boolean isValueDateOnOrAfterTradeDate() {
        return tradeDate == null || valueDate == null || !valueDate.isBefore(tradeDate);
    }
}
