package com.omnigrade.repository;

import com.omnigrade.domain.EvaluationEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<EvaluationEntity, UUID> {
    Optional<EvaluationEntity> findBySubmissionId(UUID submissionId);
}
