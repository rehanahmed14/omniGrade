package com.omnigrade.repository;

import com.omnigrade.domain.PracticeSessionEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeSessionRepository extends JpaRepository<PracticeSessionEntity, UUID> {
    Optional<PracticeSessionEntity> findByQuestionIdAndStudentId(UUID questionId, UUID studentId);
}
