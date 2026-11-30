package com.inframonitor.metrics.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "metrics.retention.enabled", havingValue = "true", matchIfMissing = true)
public class MetricsRetentionService {
    private static final Logger log = LoggerFactory.getLogger(MetricsRetentionService.class);
    private final MetricsRetentionBatchService batchService;
    private final int days;
    private final int batchSize;

    public MetricsRetentionService(MetricsRetentionBatchService batchService,
                                   @Value("${metrics.retention.days:7}") int days,
                                   @Value("${metrics.retention.batch-size:1000}") int batchSize) {
        if (days < 1 || batchSize < 1 || batchSize > 10000) {
            throw new IllegalArgumentException("Retention days must be positive and batch size must be 1..10000");
        }
        this.batchService = batchService;
        this.days = days;
        this.batchSize = batchSize;
    }

    public void deleteExpiredMetrics() {
        // Keep the cutoff fixed while draining this run's backlog.
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        long total = 0;
        try {
            int deleted;
            do {
                if (Thread.currentThread().isInterrupted()) {
                    break;
                }
                deleted = batchService.deleteBatch(cutoff, batchSize);
                total += deleted;
            } while (deleted == batchSize);
            log.info("Metric retention completed: deleted {} server samples, cutoff {}", total, cutoff);
        } catch (RuntimeException error) {
            // The failed batch rolls back; already committed batches stay deleted.
            log.error("Metric retention failed after deleting {} server samples; next scheduled run will retry", total, error);
        }
    }

}
