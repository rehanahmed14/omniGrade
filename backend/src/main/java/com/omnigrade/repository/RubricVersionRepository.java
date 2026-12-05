package com.omnigrade.repository;

import com.omnigrade.domain.RubricVersionEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RubricVersionRepository extends JpaRepository<RubricVersionEntity, UUID> {
    List<RubricVersionEntity> findByQuestionIdOrderByVersionNumberDesc(UUID questionId);
    Optional<RubricVersionEntity> findByQuestionIdAndActiveTrue(UUID questionId);
    Optional<RubricVersionEntity> findTopByQuestionIdOrderByVersionNumberDesc(UUID questionId);
}
