package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "class_enrollments")
public class ClassEnrollmentEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private ClassEntity clazz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private UserEntity student;

    @Column(name = "enrolled_at", nullable = false)
    private Instant enrolledAt;

    protected ClassEnrollmentEntity() {}

    public ClassEnrollmentEntity(UUID id, ClassEntity clazz, UserEntity student, Instant enrolledAt) {
        this.id = id;
        this.clazz = clazz;
        this.student = student;
        this.enrolledAt = enrolledAt;
    }

    public UUID getId() { return id; }
    public ClassEntity getClazz() { return clazz; }
    public UserEntity getStudent() { return student; }
    public Instant getEnrolledAt() { return enrolledAt; }
}
