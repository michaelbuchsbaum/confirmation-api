package com.example.confirmations.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Plain unit tests of the entity's rules: no Spring, no database, so they run in milliseconds. */
class ConfirmationTest {

    @Test
    void startsAsReceived() {
        assertThat(sample().getStatus()).isEqualTo(ConfirmationStatus.RECEIVED);
    }

    @Test
    void rejectsValueDateBeforeTradeDate() {
        assertThatThrownBy(() -> new Confirmation("T1", "BANK_A", LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 13), "EURUSD", Side.BUY, BigDecimal.TEN, BigDecimal.ONE, "ACC"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void amendChangesOnlyTheFieldsGiven() {
        Confirmation c = sample();

        c.amend(null, null, null, "NEW-ACCOUNT");

        assertThat(c.getSettlementAccount()).isEqualTo("NEW-ACCOUNT");
        assertThat(c.getNotional()).isEqualByComparingTo("5000000.00");
    }

    @Test
    void cannotAmendOnceCancelled() {
        Confirmation c = sample();
        c.cancel();

        assertThatThrownBy(() -> c.amend(BigDecimal.TEN, null, null, null))
                .isInstanceOf(InvalidStateException.class);
    }

    @Test
    void cannotCancelTwice() {
        Confirmation c = sample();
        c.cancel();

        assertThatThrownBy(c::cancel).isInstanceOf(InvalidStateException.class);
    }

    private static Confirmation sample() {
        return ConfirmationRepositoryTest.confirmation("BANK_A", "BKA-1");
    }
}
