package com.omnigrade.repository;

import com.omnigrade.domain.DefenseThreadEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DefenseThreadRepository extends JpaRepository<DefenseThreadEntity, UUID> {
    Optional<DefenseThreadEntity> findBySubmissionId(UUID submissionId);
}
