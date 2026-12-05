package com.omnigrade.repository;

import com.omnigrade.domain.EvaluationCriterionEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationCriterionRepository extends JpaRepository<EvaluationCriterionEntity, UUID> {
    List<EvaluationCriterionEntity> findByEvaluationIdOrderByOrderIndexAsc(UUID evaluationId);
}
