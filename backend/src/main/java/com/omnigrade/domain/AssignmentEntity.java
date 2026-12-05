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
@Table(name = "assignments")
public class AssignmentEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private ClassEntity clazz;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AssignmentEntity() {}

    public AssignmentEntity(
            UUID id,
            ClassEntity clazz,
            String title,
            String description,
            Instant dueAt,
            boolean published,
            Instant createdAt) {
        this.id = id;
        this.clazz = clazz;
        this.title = title;
        this.description = description;
        this.dueAt = dueAt;
        this.published = published;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public ClassEntity getClazz() { return clazz; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Instant getDueAt() { return dueAt; }
    public boolean isPublished() { return published; }
    public Instant getCreatedAt() { return createdAt; }

    public void setPublished(boolean published) { this.published = published; }
}
