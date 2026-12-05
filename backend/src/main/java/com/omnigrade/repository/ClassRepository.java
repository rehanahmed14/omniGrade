package com.omnigrade.repository;

import com.omnigrade.domain.ClassEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassRepository extends JpaRepository<ClassEntity, UUID> {
    List<ClassEntity> findByTeacherIdOrderByCreatedAtDesc(UUID teacherId);
    Optional<ClassEntity> findByJoinCodeIgnoreCase(String joinCode);
    boolean existsByJoinCodeIgnoreCase(String joinCode);
}
