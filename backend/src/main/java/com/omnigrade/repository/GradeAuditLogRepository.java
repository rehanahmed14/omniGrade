package com.omnigrade.repository;

import com.omnigrade.domain.GradeAuditLogEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeAuditLogRepository extends JpaRepository<GradeAuditLogEntity, UUID> {
    List<GradeAuditLogEntity> findBySubmissionIdOrderByCreatedAtAsc(UUID submissionId);
}
