package com.omnigrade.service;

import com.omnigrade.domain.GradeAuditLogEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.repository.GradeAuditLogRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final GradeAuditLogRepository auditRepository;

    public AuditService(GradeAuditLogRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Transactional
    public void record(
            SubmissionEntity submission,
            UserEntity actor,
            String actorRole,
            String action,
            BigDecimal previousTotalMarks,
            BigDecimal newTotalMarks,
            String notes) {
        auditRepository.save(new GradeAuditLogEntity(
                UUID.randomUUID(),
                submission,
                actor,
                actorRole,
                action,
                previousTotalMarks,
                newTotalMarks,
                notes,
                Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<GradeAuditLogEntity> getHistory(UUID submissionId) {
        return auditRepository.findBySubmissionIdOrderByCreatedAtAsc(submissionId);
    }
}
