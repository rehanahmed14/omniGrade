package com.omnigrade.repository;

import com.omnigrade.domain.SubmissionFileEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionFileRepository extends JpaRepository<SubmissionFileEntity, UUID> {
    List<SubmissionFileEntity> findBySubmissionIdOrderByUploadedAtAsc(UUID submissionId);
}
