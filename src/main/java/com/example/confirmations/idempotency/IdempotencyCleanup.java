package com.example.confirmations.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/** Deletes idempotency records older than 24 hours. Retries happen within minutes, not days. */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyCleanup {

    static final Duration RETENTION = Duration.ofHours(24);

    private final IdempotencyRecordRepository records;

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    @Transactional
    public void deleteExpired() {
        int deleted = records.deleteOlderThan(Instant.now().minus(RETENTION));
        if (deleted > 0) {
            log.info("Deleted {} expired idempotency records", deleted);
        }
    }
}
