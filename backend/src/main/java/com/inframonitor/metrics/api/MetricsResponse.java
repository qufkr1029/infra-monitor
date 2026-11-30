package com.inframonitor.metrics.api;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MetricsResponse(
        Metrics metrics,
        @JsonProperty("received_at") Instant receivedAt
) {
    public record Metrics(
            @JsonProperty("host_id") String hostId,
            @JsonProperty("collected_at") Instant collectedAt,
            Cpu cpu,
            Memory memory,
            List<Filesystem> filesystems
    ) {
        public Metrics {
            filesystems = List.copyOf(filesystems);
        }
    }

    public record Cpu(@JsonProperty("used_percent") double usedPercent) {}

    public record Memory(
            @JsonProperty("total_bytes") long totalBytes,
            @JsonProperty("available_bytes") long availableBytes,
            @JsonProperty("used_bytes") long usedBytes,
            @JsonProperty("used_percent") double usedPercent
    ) {}

    public record Filesystem(
            String mountpoint,
            @JsonProperty("total_bytes") long totalBytes,
            @JsonProperty("used_bytes") long usedBytes,
            @JsonProperty("available_bytes") long availableBytes,
            @JsonProperty("used_percent") double usedPercent
    ) {}
}
