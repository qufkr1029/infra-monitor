package com.inframonitor.metrics.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inframonitor.metrics.domain.ServerMetric;

public interface MetricsRepository extends JpaRepository<ServerMetric, Long> {
    boolean existsByHostIdAndCollectedAt(String hostId, Instant collectedAt);

    @Query("""
            select distinct metric from ServerMetric metric
            left join fetch metric.filesystems
            where not exists (
                select newer.id from ServerMetric newer
                where newer.hostId = metric.hostId and newer.collectedAt > metric.collectedAt
            )
            order by metric.hostId
            """)
    List<ServerMetric> findLatestForAllHosts();

    @Query("""
            select distinct metric from ServerMetric metric
            left join fetch metric.filesystems
            where metric.hostId = :hostId
              and metric.collectedAt = (
                  select max(sample.collectedAt) from ServerMetric sample where sample.hostId = :hostId
              )
            """)
    Optional<ServerMetric> findLatestForHost(@Param("hostId") String hostId);

    @Query("""
            select distinct metric from ServerMetric metric
            left join fetch metric.filesystems
            where metric.hostId = :hostId
              and metric.collectedAt >= :since and metric.collectedAt <= :until
            order by metric.collectedAt
            """)
    List<ServerMetric> findHistory(@Param("hostId") String hostId,
                                   @Param("since") Instant since, @Param("until") Instant until);

    @Query(value = """
            SELECT id FROM server_metrics
            WHERE collected_at < :cutoff
            ORDER BY collected_at, id
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<Long> findExpiredIdsForDeletion(@Param("cutoff") Instant cutoff,
                                         @Param("batchSize") int batchSize);

    @Modifying
    @Query("delete from FilesystemMetric filesystem where filesystem.metric.id in :ids")
    int deleteFilesystemsByMetricIds(@Param("ids") List<Long> ids);

    @Modifying
    @Query("delete from ServerMetric metric where metric.id in :ids")
    int deleteMetricsByIds(@Param("ids") List<Long> ids);

}
