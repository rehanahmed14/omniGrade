package com.omnigrade.repository;

import com.omnigrade.domain.PracticeAttemptEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeAttemptRepository extends JpaRepository<PracticeAttemptEntity, UUID> {
    List<PracticeAttemptEntity> findBySessionIdOrderByAttemptNumberAsc(UUID sessionId);
}
