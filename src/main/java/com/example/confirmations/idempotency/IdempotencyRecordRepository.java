package com.example.confirmations.idempotency;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRecordRepository extends Repository<IdempotencyRecord, UUID> {

    IdempotencyRecord save(IdempotencyRecord record);

    Optional<IdempotencyRecord> findByCounterpartyAndIdempotencyKey(String counterparty, String idempotencyKey);

    /** Bulk delete in one SQL statement; returns the number of rows removed. */
    @Modifying
    @Query("delete from IdempotencyRecord r where r.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
