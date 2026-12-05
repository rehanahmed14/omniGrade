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
@Table(name = "defense_messages")
public class DefenseMessageEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "thread_id", nullable = false)
    private DefenseThreadEntity thread;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private UserEntity sender;

    @Column(name = "sender_role", nullable = false, length = 32)
    private String senderRole;

    @Column(name = "criterion_code", length = 32)
    private String criterionCode;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DefenseMessageEntity() {}

    public DefenseMessageEntity(
            UUID id,
            DefenseThreadEntity thread,
            UserEntity sender,
            String senderRole,
            String criterionCode,
            String body,
            Instant createdAt) {
        this.id = id;
        this.thread = thread;
        this.sender = sender;
        this.senderRole = senderRole;
        this.criterionCode = criterionCode;
        this.body = body;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public DefenseThreadEntity getThread() { return thread; }
    public UserEntity getSender() { return sender; }
    public String getSenderRole() { return senderRole; }
    public String getCriterionCode() { return criterionCode; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
}
