package com.omnigrade.controller;

import com.omnigrade.domain.AssignmentEntity;
import com.omnigrade.domain.ClassEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.repository.AssignmentRepository;
import com.omnigrade.service.AccessControlService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Transactional(readOnly = true)
public class AssignmentController {

    public record CreateAssignmentRequest(
            @NotBlank @Size(min = 2, max = 200) String title,
            String description,
            Instant dueAt,
            Boolean published) {}

    public record PublishRequest(boolean published) {}

    public record AssignmentResponse(
            UUID id,
            UUID classId,
            String title,
            String description,
            Instant dueAt,
            boolean published,
            Instant createdAt) {}

    private final AssignmentRepository assignmentRepository;
    private final AccessControlService accessControl;

    public AssignmentController(
            AssignmentRepository assignmentRepository,
            AccessControlService accessControl) {
        this.assignmentRepository = assignmentRepository;
        this.accessControl = accessControl;
    }

    @GetMapping("/classes/{classId}/assignments")
    public List<AssignmentResponse> listAssignments(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireClassAccess(classId, user);
        List<AssignmentEntity> items = user.getRole() == UserRole.TEACHER
                ? assignmentRepository.findByClazzIdOrderByCreatedAtDesc(classId)
                : assignmentRepository.findByClazzIdAndPublishedTrueOrderByCreatedAtDesc(classId);
        return items.stream().map(this::toResponse).toList();
    }

    @PostMapping("/classes/{classId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AssignmentResponse createAssignment(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody CreateAssignmentRequest req) {
        ClassEntity clazz = accessControl.requireTeacherOwnsClass(classId, user);
        AssignmentEntity entity = new AssignmentEntity(
                UUID.randomUUID(),
                clazz,
                req.title().trim(),
                req.description(),
                req.dueAt(),
                Boolean.TRUE.equals(req.published()),
                Instant.now());
        assignmentRepository.save(entity);
        return toResponse(entity);
    }

    @GetMapping("/assignments/{assignmentId}")
    public AssignmentResponse getAssignment(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserEntity user) {
        return toResponse(accessControl.requireAssignmentAccess(assignmentId, user));
    }

    @PatchMapping("/assignments/{assignmentId}/publish")
    @Transactional
    public AssignmentResponse setPublished(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserEntity user,
            @RequestBody PublishRequest req) {
        AssignmentEntity assignment = accessControl.requireTeacherOwnsAssignment(assignmentId, user);
        assignment.setPublished(req.published());
        assignmentRepository.save(assignment);
        return toResponse(assignment);
    }

    private AssignmentResponse toResponse(AssignmentEntity a) {
        return new AssignmentResponse(
                a.getId(),
                a.getClazz().getId(),
                a.getTitle(),
                a.getDescription(),
                a.getDueAt(),
                a.isPublished(),
                a.getCreatedAt());
    }
}
