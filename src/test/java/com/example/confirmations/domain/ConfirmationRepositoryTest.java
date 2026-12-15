package com.example.confirmations.domain;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JPA slice test: only entities, repositories and an in-memory database are started.
 * Each test runs in a transaction that is rolled back afterwards.
 */
@DataJpaTest
class ConfirmationRepositoryTest {

    @Autowired
    ConfirmationRepository repository;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void savesAndReadsBackAConfirmation() {
        Confirmation saved = repository.save(confirmation("BANK_A", "BKA-1"));

        // Write to the database and empty Hibernate's cache, so the read below really hits the database.
        entityManager.flush();
        entityManager.clear();

        Confirmation found = repository.findByIdAndCounterparty(saved.getId(), "BANK_A").orElseThrow();
        assertThat(found.getTradeRef()).isEqualTo("BKA-1");
        assertThat(found.getStatus()).isEqualTo(ConfirmationStatus.RECEIVED);
        assertThat(found.getNotional()).isEqualByComparingTo("5000000.00");
        assertThat(found.getRate()).isEqualByComparingTo("1.08425");
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getVersion()).isZero();
    }

    @Test
    void anotherBankCannotFindIt() {
        Confirmation saved = repository.save(confirmation("BANK_A", "BKA-1"));
        entityManager.flush();

        assertThat(repository.findByIdAndCounterparty(saved.getId(), "BANK_B")).isEmpty();
    }

    @Test
    void sameTradeRefTwiceForOneBankIsRejected() {
        repository.save(confirmation("BANK_A", "BKA-1"));
        repository.save(confirmation("BANK_A", "BKA-1"));

        // Flush through the repository: Spring translates Hibernate's exception into its own
        // DataIntegrityViolationException, which the API maps to 409. (TestEntityManager.flush()
        // would throw Hibernate's raw ConstraintViolationException instead.)
        assertThatThrownBy(() -> repository.flush()).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void twoBanksMayUseTheSameTradeRef() {
        repository.save(confirmation("BANK_A", "SHARED-1"));
        repository.save(confirmation("BANK_B", "SHARED-1"));

        entityManager.flush();   // no exception
    }

    @Test
    void searchFiltersByBankAndOptionalStatus() {
        repository.save(confirmation("BANK_A", "BKA-1"));
        Confirmation cancelled = repository.save(confirmation("BANK_A", "BKA-2"));
        cancelled.cancel();
        repository.save(confirmation("BANK_B", "BKB-1"));
        entityManager.flush();

        Page<Confirmation> all = repository.search("BANK_A", null, null, PageRequest.of(0, 10));
        Page<Confirmation> onlyCancelled = repository.search("BANK_A", ConfirmationStatus.CANCELLED, null,
                PageRequest.of(0, 10));

        assertThat(all.getTotalElements()).isEqualTo(2);
        assertThat(onlyCancelled.getContent()).extracting(Confirmation::getTradeRef).containsExactly("BKA-2");
    }

    @Test
    void updatesIncrementTheVersion() {
        Confirmation saved = repository.save(confirmation("BANK_A", "BKA-1"));
        entityManager.flush();

        saved.amend(new BigDecimal("6000000.00"), null, null, null);
        entityManager.flush();

        assertThat(saved.getVersion()).isEqualTo(1);
    }

    static Confirmation confirmation(String counterparty, String tradeRef) {
        return new Confirmation(tradeRef, counterparty, LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 16),
                "EURUSD", Side.BUY, new BigDecimal("5000000.00"), new BigDecimal("1.08425"), "NOSTRO-USD-001");
    }
}
