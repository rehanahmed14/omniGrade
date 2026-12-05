package com.omnigrade.controller;

import com.omnigrade.domain.ClassEnrollmentEntity;
import com.omnigrade.domain.ClassEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.ClassEnrollmentRepository;
import com.omnigrade.repository.ClassRepository;
import com.omnigrade.service.AccessControlService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/classes")
@Transactional(readOnly = true)
public class ClassController {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    public record CreateClassRequest(
            @NotBlank @Size(min = 2, max = 160) String name,
            @NotBlank @Size(min = 2, max = 32) String courseCode) {}

    public record JoinClassRequest(@NotBlank @Size(min = 4, max = 16) String joinCode) {}

    public record ClassResponse(
            UUID id,
            String name,
            String courseCode,
            String joinCode,
            String teacherName,
            Instant createdAt) {}

    public record StudentSummary(UUID id, String fullName, String email, Instant enrolledAt) {}

    private final ClassRepository classRepository;
    private final ClassEnrollmentRepository enrollmentRepository;
    private final AccessControlService accessControl;

    public ClassController(
            ClassRepository classRepository,
            ClassEnrollmentRepository enrollmentRepository,
            AccessControlService accessControl) {
        this.classRepository = classRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.accessControl = accessControl;
    }

    @GetMapping
    public List<ClassResponse> listClasses(@AuthenticationPrincipal UserEntity user) {
        if (user.getRole() == UserRole.TEACHER) {
            return classRepository.findByTeacherIdOrderByCreatedAtDesc(user.getId())
                    .stream().map(this::toResponse).toList();
        }
        return enrollmentRepository.findByStudentIdOrderByEnrolledAtDesc(user.getId())
                .stream().map(e -> toResponse(e.getClazz())).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ClassResponse createClass(
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody CreateClassRequest req) {
        if (user.getRole() != UserRole.TEACHER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only teachers can create classes");
        }
        ClassEntity entity = new ClassEntity(
                UUID.randomUUID(),
                user,
                req.name().trim(),
                req.courseCode().trim().toUpperCase(),
                generateUniqueJoinCode(),
                Instant.now());
        classRepository.save(entity);
        return toResponse(entity);
    }

    @PostMapping("/join")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ClassResponse joinClass(
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody JoinClassRequest req) {
        if (user.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only students can join classes");
        }
        ClassEntity clazz = classRepository.findByJoinCodeIgnoreCase(req.joinCode().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INVALID_JOIN_CODE", "No class found with that join code"));
        if (!enrollmentRepository.existsByClazzIdAndStudentId(clazz.getId(), user.getId())) {
            enrollmentRepository.save(new ClassEnrollmentEntity(UUID.randomUUID(), clazz, user, Instant.now()));
        }
        return toResponse(clazz);
    }

    @GetMapping("/{classId}")
    public ClassResponse getClass(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserEntity user) {
        return toResponse(accessControl.requireClassAccess(classId, user));
    }

    @GetMapping("/{classId}/students")
    public List<StudentSummary> listStudents(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireTeacherOwnsClass(classId, user);
        return enrollmentRepository.findByClazzIdOrderByEnrolledAtAsc(classId).stream()
                .map(e -> new StudentSummary(
                        e.getStudent().getId(),
                        e.getStudent().getFullName(),
                        e.getStudent().getEmail(),
                        e.getEnrolledAt()))
                .toList();
    }

    private String generateUniqueJoinCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 6; i++) {
                sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            }
            String code = sb.toString();
            if (!classRepository.existsByJoinCodeIgnoreCase(code)) {
                return code;
            }
        }
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private ClassResponse toResponse(ClassEntity c) {
        return new ClassResponse(
                c.getId(),
                c.getName(),
                c.getCourseCode(),
                c.getJoinCode(),
                c.getTeacher().getFullName(),
                c.getCreatedAt());
    }
}
