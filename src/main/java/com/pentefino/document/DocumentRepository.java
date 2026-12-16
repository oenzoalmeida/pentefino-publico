package com.pentefino.document;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.*;
public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {
    Optional<DocumentEntity> findByIdAndUserId(UUID id, UUID userId);
    List<DocumentEntity> findByStatusAndExpiresAtBefore(DocumentEntity.Status status, Instant instant);
}
