package com.inframonitor.metrics.scheduling;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.inframonitor.metrics.application.MetricsRetentionService;

@Component
@ConditionalOnProperty(name = "metrics.retention.enabled", havingValue = "true", matchIfMissing = true)
public class MetricsRetentionScheduler {
    private final MetricsRetentionService service;

    public MetricsRetentionScheduler(MetricsRetentionService service) {
        this.service = service;
    }

    @Scheduled(cron = "${metrics.retention.cron:0 0 * * * *}", zone = "UTC")
    public void deleteExpiredMetrics() {
        service.deleteExpiredMetrics();
    }
}
