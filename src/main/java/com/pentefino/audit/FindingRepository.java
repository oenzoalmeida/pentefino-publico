package com.pentefino.audit;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface FindingRepository extends JpaRepository<AuditFinding,UUID>{List<AuditFinding> findByAuditIdOrderBySortOrder(UUID auditId);void deleteByAuditId(UUID auditId);}
