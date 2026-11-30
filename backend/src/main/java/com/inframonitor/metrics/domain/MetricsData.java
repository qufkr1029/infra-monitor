package com.inframonitor.metrics.domain;

import java.time.Instant;
import java.util.List;

public record MetricsData(String hostId, Instant collectedAt, Cpu cpu, Memory memory,
                          List<Filesystem> filesystems) {
    public MetricsData {
        filesystems = List.copyOf(filesystems);
    }

    public record Cpu(double usedPercent) {}

    public record Memory(long totalBytes, long availableBytes, long usedBytes, double usedPercent) {}

    public record Filesystem(String mountpoint, long totalBytes, long usedBytes,
                             long availableBytes, double usedPercent) {}
}
