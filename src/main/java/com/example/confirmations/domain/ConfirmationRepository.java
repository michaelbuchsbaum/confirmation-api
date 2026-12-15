package com.example.confirmations.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Extends the bare Repository on purpose: only the methods declared here exist, and every
 * lookup requires a counterparty, so no code can accidentally read another bank's data.
 */
public interface ConfirmationRepository extends Repository<Confirmation, UUID> {

    Confirmation save(Confirmation confirmation);

    /** Writes pending changes now, so constraint violations surface inside the service. */
    void flush();

    Optional<Confirmation> findByIdAndCounterparty(UUID id, String counterparty);

    /** status and tradeDate are optional filters: null means "any". */
    @Query("""
            select c from Confirmation c
            where c.counterparty = :counterparty
              and (:status is null or c.status = :status)
              and (:tradeDate is null or c.tradeDate = :tradeDate)
            """)
    Page<Confirmation> search(@Param("counterparty") String counterparty,
                              @Param("status") ConfirmationStatus status,
                              @Param("tradeDate") LocalDate tradeDate,
                              Pageable pageable);
}
