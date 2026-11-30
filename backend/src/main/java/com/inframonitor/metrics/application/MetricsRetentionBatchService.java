package com.inframonitor.metrics.application;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.inframonitor.metrics.persistence.MetricsRepository;

@Service
public class MetricsRetentionBatchService {
    private final MetricsRepository repository;

    public MetricsRetentionBatchService(MetricsRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, timeout = 30)
    public int deleteBatch(Instant cutoff, int batchSize) {
        var ids = repository.findExpiredIdsForDeletion(cutoff, batchSize);
        if (ids.isEmpty()) {
            return 0;
        }

        // Bulk JPQL deletion does not trigger entity cascades, so delete children first.
        repository.deleteFilesystemsByMetricIds(ids);
        return repository.deleteMetricsByIds(ids);
    }
}
