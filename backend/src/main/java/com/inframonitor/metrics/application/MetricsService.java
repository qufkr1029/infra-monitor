package com.inframonitor.metrics.application;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inframonitor.metrics.api.MetricsRequest;
import com.inframonitor.metrics.api.MetricsResponse;
import com.inframonitor.metrics.domain.ServerMetric;
import com.inframonitor.metrics.persistence.MetricsRepository;

@Service
public class MetricsService {
    private final MetricsRepository repository;
    private final MetricsWriteService writer;

    public MetricsService(MetricsRepository repository, MetricsWriteService writer) {
        this.repository = repository;
        this.writer = writer;
    }

    public void accept(MetricsRequest metrics) {
        try {
            writer.insert(MetricsMapper.toData(metrics));
        } catch (DataIntegrityViolationException error) {
            // Check after the write transaction rolls back, including concurrent duplicates.
            if (!repository.existsByHostIdAndCollectedAt(metrics.hostId(),
                    ServerMetric.storageTimestamp(metrics.collectedAt()))) {
                throw error;
            }
        }
    }

    @Transactional(readOnly = true)
    public List<MetricsResponse> findLatestForAllHosts() {
        return repository.findLatestForAllHosts().stream().map(MetricsMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Optional<MetricsResponse> findLatestForHost(String hostId) {
        return repository.findLatestForHost(hostId).map(MetricsMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<MetricsResponse> findHistory(String hostId, int minutes) {
        var until = java.time.Instant.now();
        return repository.findHistory(hostId, until.minusSeconds(minutes * 60L), until)
                .stream().map(MetricsMapper::toResponse).toList();
    }

}
