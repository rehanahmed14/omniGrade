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
@Table(name = "classes")
public class ClassEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private UserEntity teacher;

    @Column(nullable = false)
    private String name;

    @Column(name = "course_code", nullable = false, length = 64)
    private String courseCode;

    @Column(name = "join_code", nullable = false, unique = true, length = 16)
    private String joinCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ClassEntity() {}

    public ClassEntity(UUID id, UserEntity teacher, String name, String courseCode, String joinCode, Instant createdAt) {
        this.id = id;
        this.teacher = teacher;
        this.name = name;
        this.courseCode = courseCode;
        this.joinCode = joinCode;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UserEntity getTeacher() { return teacher; }
    public String getName() { return name; }
    public String getCourseCode() { return courseCode; }
    public String getJoinCode() { return joinCode; }
    public Instant getCreatedAt() { return createdAt; }
}
