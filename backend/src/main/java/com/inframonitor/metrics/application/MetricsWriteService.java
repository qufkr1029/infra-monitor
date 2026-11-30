package com.inframonitor.metrics.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inframonitor.metrics.domain.MetricsData;
import com.inframonitor.metrics.domain.ServerMetric;
import com.inframonitor.metrics.persistence.MetricsRepository;

@Service
public class MetricsWriteService {
    private final MetricsRepository repository;

    public MetricsWriteService(MetricsRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void insert(MetricsData metrics) {
        var timestamp = ServerMetric.storageTimestamp(metrics.collectedAt());
        if (!repository.existsByHostIdAndCollectedAt(metrics.hostId(), timestamp)) {
            repository.saveAndFlush(new ServerMetric(metrics));
        }
    }
}
