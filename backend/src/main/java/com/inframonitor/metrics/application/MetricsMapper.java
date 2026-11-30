package com.inframonitor.metrics.application;

import com.inframonitor.metrics.api.MetricsRequest;
import com.inframonitor.metrics.api.MetricsResponse;
import com.inframonitor.metrics.domain.MetricsData;
import com.inframonitor.metrics.domain.ServerMetric;

final class MetricsMapper {
    private MetricsMapper() {}

    static MetricsData toData(MetricsRequest request) {
        return new MetricsData(request.hostId(), request.collectedAt(),
                new MetricsData.Cpu(request.cpu().usedPercent()),
                new MetricsData.Memory(request.memory().totalBytes(), request.memory().availableBytes(),
                        request.memory().usedBytes(), request.memory().usedPercent()),
                request.filesystems().stream().map(filesystem -> new MetricsData.Filesystem(
                        filesystem.mountpoint(), filesystem.totalBytes(), filesystem.usedBytes(),
                        filesystem.availableBytes(), filesystem.usedPercent())).toList());
    }

    static MetricsResponse toResponse(ServerMetric entity) {
        MetricsData data = entity.toData();
        return new MetricsResponse(new MetricsResponse.Metrics(data.hostId(), data.collectedAt(),
                new MetricsResponse.Cpu(data.cpu().usedPercent()),
                new MetricsResponse.Memory(data.memory().totalBytes(), data.memory().availableBytes(),
                        data.memory().usedBytes(), data.memory().usedPercent()),
                data.filesystems().stream().map(filesystem -> new MetricsResponse.Filesystem(
                        filesystem.mountpoint(), filesystem.totalBytes(), filesystem.usedBytes(),
                        filesystem.availableBytes(), filesystem.usedPercent())).toList()), entity.getReceivedAt());
    }
}
