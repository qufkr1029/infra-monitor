package com.inframonitor.metrics.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Comment;

@Entity
@Comment("서버별 CPU·메모리 수집 이력")
@Check(name = "ck_server_metrics_values", constraints = "cpu_used_percent BETWEEN 0 AND 100 AND memory_total_bytes > 0 AND memory_used_bytes >= 0 AND memory_available_bytes >= 0 AND memory_used_percent BETWEEN 0 AND 100 AND memory_used_bytes <= memory_total_bytes AND memory_available_bytes <= memory_total_bytes - memory_used_bytes")
@Table(name = "server_metrics", indexes = {
        @Index(name = "ux_server_metrics_host_collected", columnList = "host_id, collected_at DESC", unique = true),
        @Index(name = "ix_server_metrics_collected_id", columnList = "collected_at, id")})
public class ServerMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Comment("서버 수집 기록 ID")
    private Long id;

    @Column(name = "host_id", nullable = false, length = 255)
    @Comment("모니터링 대상 서버 식별자")
    private String hostId;
    @Column(name = "collected_at", nullable = false)
    @Comment("수집기 측정 시각 (UTC)")
    private Instant collectedAt;
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "received_at", nullable = false)
    @Comment("WAS 수신 시각 (UTC)")
    private Instant receivedAt;
    @Column(name = "cpu_used_percent", nullable = false)
    @Comment("전체 CPU 사용률 (%)")
    private double cpuUsedPercent;
    @Column(name = "memory_total_bytes", nullable = false)
    @Comment("전체 메모리 (바이트)")
    private long memoryTotalBytes;
    @Column(name = "memory_used_bytes", nullable = false)
    @Comment("사용 메모리 (바이트)")
    private long memoryUsedBytes;
    @Column(name = "memory_available_bytes", nullable = false)
    @Comment("가용 메모리 (바이트)")
    private long memoryAvailableBytes;
    @Column(name = "memory_used_percent", nullable = false)
    @Comment("메모리 사용률 (%)")
    private double memoryUsedPercent;

    @OneToMany(mappedBy = "metric", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<FilesystemMetric> filesystems = new ArrayList<>();

    protected ServerMetric() {}

    public ServerMetric(MetricsData request) {
        hostId = request.hostId();
        collectedAt = storageTimestamp(request.collectedAt());
        receivedAt = storageTimestamp(Instant.now());
        cpuUsedPercent = request.cpu().usedPercent();
        memoryTotalBytes = request.memory().totalBytes();
        memoryUsedBytes = request.memory().usedBytes();
        memoryAvailableBytes = request.memory().availableBytes();
        memoryUsedPercent = request.memory().usedPercent();
        for (int position = 0; position < request.filesystems().size(); position++) {
            filesystems.add(new FilesystemMetric(this, position, request.filesystems().get(position)));
        }
    }

    public static Instant storageTimestamp(Instant timestamp) {
        return timestamp.truncatedTo(ChronoUnit.MICROS);
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public MetricsData toData() {
        return new MetricsData(hostId, collectedAt,
                new MetricsData.Cpu(cpuUsedPercent),
                new MetricsData.Memory(memoryTotalBytes, memoryAvailableBytes, memoryUsedBytes, memoryUsedPercent),
                filesystems.stream().map(FilesystemMetric::toMetric).toList());
    }
}
