package com.omnigrade.repository;

import com.omnigrade.domain.AssignmentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<AssignmentEntity, UUID> {
    List<AssignmentEntity> findByClazzIdOrderByCreatedAtDesc(UUID classId);
    List<AssignmentEntity> findByClazzIdAndPublishedTrueOrderByCreatedAtDesc(UUID classId);
}
