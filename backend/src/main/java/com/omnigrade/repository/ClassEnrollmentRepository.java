package com.omnigrade.repository;

import com.omnigrade.domain.ClassEnrollmentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassEnrollmentRepository extends JpaRepository<ClassEnrollmentEntity, UUID> {
    boolean existsByClazzIdAndStudentId(UUID classId, UUID studentId);
    List<ClassEnrollmentEntity> findByStudentIdOrderByEnrolledAtDesc(UUID studentId);
    List<ClassEnrollmentEntity> findByClazzIdOrderByEnrolledAtAsc(UUID classId);
}
