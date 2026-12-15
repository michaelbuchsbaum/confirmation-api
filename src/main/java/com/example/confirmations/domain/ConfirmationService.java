package com.example.confirmations.domain;

import com.example.confirmations.idempotency.IdempotencyKeyMismatchException;
import com.example.confirmations.idempotency.IdempotencyRecord;
import com.example.confirmations.idempotency.IdempotencyRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Business operations on confirmations. Every method takes the caller's counterparty,
 * which the controller reads from the access token.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfirmationService {

    private final ConfirmationRepository confirmations;
    private final IdempotencyRecordRepository idempotencyRecords;

    /**
     * Creates a confirmation, or returns the original one when the same Idempotency-Key is sent
     * again with the same body. The confirmation and its idempotency record are saved in one
     * transaction, so a crash can never leave one without the other.
     */
    @Transactional
    public CreateResult create(String counterparty, String idempotencyKey,
                               String requestHash, Confirmation newConfirmation) {

        var existing = idempotencyRecords.findByCounterpartyAndIdempotencyKey(counterparty, idempotencyKey);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (!record.getRequestHash().equals(requestHash)) {
                throw new IdempotencyKeyMismatchException(
                        "Idempotency-Key was already used with a different request body");
            }
            log.info("Replaying idempotent create for key {}", idempotencyKey);
            Confirmation original = get(counterparty, record.getConfirmationId());
            return new CreateResult(original, true);
        }

        Confirmation saved = confirmations.save(newConfirmation);
        idempotencyRecords.save(new IdempotencyRecord(counterparty, idempotencyKey, requestHash, saved.getId()));
        confirmations.flush();   // a duplicate tradeRef or key fails here, inside this method
        log.info("Created confirmation {} for trade {}", saved.getId(), saved.getTradeRef());
        return new CreateResult(saved, false);
    }

    @Transactional(readOnly = true)
    public Confirmation get(String counterparty, UUID id) {
        return confirmations.findByIdAndCounterparty(id, counterparty)
                .orElseThrow(() -> new ConfirmationNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Page<Confirmation> search(String counterparty, ConfirmationStatus status,
                                     LocalDate tradeDate, Pageable pageable) {
        return confirmations.search(counterparty, status, tradeDate, pageable);
    }

    /** No save() call needed: Hibernate writes the changes to a loaded entity when the transaction commits. */
    @Transactional
    public Confirmation amend(String counterparty, UUID id, BigDecimal notional, BigDecimal rate,
                              LocalDate valueDate, String settlementAccount) {
        Confirmation confirmation = get(counterparty, id);
        confirmation.amend(notional, rate, valueDate, settlementAccount);
        confirmations.flush();   // so the response shows the new updatedAt and version conflicts surface here
        log.info("Amended confirmation {}", id);
        return confirmation;
    }

    @Transactional
    public Confirmation cancel(String counterparty, UUID id) {
        Confirmation confirmation = get(counterparty, id);
        confirmation.cancel();
        confirmations.flush();
        log.info("Cancelled confirmation {}", id);
        return confirmation;
    }
}
