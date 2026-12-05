package com.omnigrade.repository;

import com.omnigrade.domain.DefenseMessageEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DefenseMessageRepository extends JpaRepository<DefenseMessageEntity, UUID> {
    List<DefenseMessageEntity> findByThreadIdOrderByCreatedAtAsc(UUID threadId);
}
