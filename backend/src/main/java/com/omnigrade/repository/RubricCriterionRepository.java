package com.omnigrade.repository;

import com.omnigrade.domain.RubricCriterionEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RubricCriterionRepository extends JpaRepository<RubricCriterionEntity, UUID> {
    List<RubricCriterionEntity> findByRubricVersionIdOrderByOrderIndexAsc(UUID rubricVersionId);
}
