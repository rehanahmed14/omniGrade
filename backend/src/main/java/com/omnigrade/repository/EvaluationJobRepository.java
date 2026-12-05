package com.omnigrade.repository;

import com.omnigrade.domain.EvaluationJobEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationJobRepository extends JpaRepository<EvaluationJobEntity, UUID> {
    Optional<EvaluationJobEntity> findTopBySubmissionIdOrderByCreatedAtDesc(UUID submissionId);
}
