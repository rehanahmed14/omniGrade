package com.omnigrade.repository;

import com.omnigrade.domain.QuestionEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<QuestionEntity, UUID> {
    List<QuestionEntity> findByAssignmentIdOrderByOrderIndexAsc(UUID assignmentId);
}
