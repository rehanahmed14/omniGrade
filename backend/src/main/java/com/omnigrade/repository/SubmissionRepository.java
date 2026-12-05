package com.omnigrade.repository;

import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionStatus;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<SubmissionEntity, UUID> {
    List<SubmissionEntity> findByAssignmentIdOrderBySubmittedAtDesc(UUID assignmentId);
    List<SubmissionEntity> findByAssignmentIdAndStudentIdOrderBySubmittedAtDesc(UUID assignmentId, UUID studentId);
    List<SubmissionEntity> findByAssignmentClazzIdAndStatusInOrderBySubmittedAtDesc(
            UUID classId, Collection<SubmissionStatus> statuses);
}
