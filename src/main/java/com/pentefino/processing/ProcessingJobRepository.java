package com.pentefino.processing;
import org.springframework.data.jpa.repository.*; import java.time.Instant; import java.util.*;
public interface ProcessingJobRepository extends JpaRepository<ProcessingJob,UUID>{
    @Query(value="SELECT * FROM processing_jobs WHERE status = 'PENDING' AND available_at <= :now ORDER BY created_at LIMIT 1 FOR UPDATE SKIP LOCKED",nativeQuery=true)
    Optional<ProcessingJob> claimable(Instant now);
    Optional<ProcessingJob> findFirstByAuditIdAndJobTypeOrderByCreatedAtDesc(UUID auditId,ProcessingJob.Type type);
    @Modifying
    void deleteByAuditId(UUID auditId);
    List<ProcessingJob> findByStatusAndHeartbeatAtBefore(ProcessingJob.Status status, Instant threshold);
    long countByStatus(ProcessingJob.Status status);
}
