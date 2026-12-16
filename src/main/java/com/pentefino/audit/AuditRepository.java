package com.pentefino.audit;
import org.springframework.data.domain.*; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface AuditRepository extends JpaRepository<AuditEntity,UUID>{Optional<AuditEntity> findByIdAndUserId(UUID id,UUID userId);Optional<AuditEntity> findByUserIdAndIdempotencyKey(UUID userId,UUID key);Page<AuditEntity> findByUserIdOrderByCreatedAtDesc(UUID userId,Pageable pageable);}
