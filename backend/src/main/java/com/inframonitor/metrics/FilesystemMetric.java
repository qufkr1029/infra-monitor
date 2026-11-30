package com.inframonitor.metrics;

import org.hibernate.annotations.Check;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Comment("수집 시점별 파일시스템 사용량")
@Check(name = "ck_filesystem_metrics_values", constraints = "position >= 0 AND total_bytes > 0 AND used_bytes >= 0 AND available_bytes >= 0 AND used_percent BETWEEN 0 AND 100 AND used_bytes <= total_bytes AND available_bytes <= total_bytes - used_bytes")
@Table(name = "filesystem_metrics", uniqueConstraints =
        @UniqueConstraint(name = "uk_filesystem_metrics_position", columnNames = {"metric_id", "position"}))
public class FilesystemMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Comment("파일시스템 수집 기록 ID")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "metric_id", nullable = false, foreignKey = @ForeignKey(name = "fk_filesystem_metrics_server"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @Comment("서버 수집 기록 ID")
    private ServerMetric metric;
    @Column(nullable = false)
    @Comment("수집 목록 순서 (0부터)")
    private int position;
    @Column(nullable = false, columnDefinition = "text")
    @Comment("마운트 경로")
    private String mountpoint;
    @Column(name = "total_bytes", nullable = false)
    @Comment("전체 용량 (바이트)")
    private long totalBytes;
    @Column(name = "used_bytes", nullable = false)
    @Comment("사용 용량 (바이트)")
    private long usedBytes;
    @Column(name = "available_bytes", nullable = false)
    @Comment("가용 용량 (바이트)")
    private long availableBytes;
    @Column(name = "used_percent", nullable = false)
    @Comment("파일시스템 사용률 (%)")
    private double usedPercent;

    protected FilesystemMetric() {}

    FilesystemMetric(ServerMetric metric, int position, MetricsRequest.Filesystem filesystem) {
        this.metric = metric;
        this.position = position;
        mountpoint = filesystem.mountpoint();
        totalBytes = filesystem.totalBytes();
        usedBytes = filesystem.usedBytes();
        availableBytes = filesystem.availableBytes();
        usedPercent = filesystem.usedPercent();
    }

    MetricsRequest.Filesystem toMetric() {
        return new MetricsRequest.Filesystem(mountpoint, totalBytes, usedBytes, availableBytes, usedPercent);
    }
}
