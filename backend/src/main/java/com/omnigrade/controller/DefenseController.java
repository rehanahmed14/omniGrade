package com.omnigrade.controller;

import com.omnigrade.controller.ReviewController.CriterionOverride;
import com.omnigrade.domain.DefenseMessageEntity;
import com.omnigrade.domain.DefenseStatus;
import com.omnigrade.domain.DefenseThreadEntity;
import com.omnigrade.domain.EvaluationCriterionEntity;
import com.omnigrade.domain.EvaluationEntity;
import com.omnigrade.domain.GradeAuditLogEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionStatus;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.DefenseMessageRepository;
import com.omnigrade.repository.DefenseThreadRepository;
import com.omnigrade.repository.EvaluationCriterionRepository;
import com.omnigrade.repository.EvaluationRepository;
import com.omnigrade.repository.SubmissionRepository;
import com.omnigrade.service.AccessControlService;
import com.omnigrade.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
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
@RequestMapping("/api/v1/submissions/{submissionId}")
@Transactional(readOnly = true)
public class DefenseController {

    public record OpenDefenseRequest(
            String criterionCode,
            @NotBlank String argument) {}

    public record PostMessageRequest(
            String criterionCode,
            @NotBlank String body) {}

    public record ResolveDefenseRequest(
            boolean approved,
            String resolutionNotes,
            @Valid List<CriterionOverride> criteria) {}

    public record DefenseMessageResponse(
            UUID id,
            String senderName,
            String senderRole,
            String criterionCode,
            String body,
            Instant createdAt) {}

    public record DefenseThreadResponse(
            UUID id,
            UUID submissionId,
            DefenseStatus status,
            int studentMessageCount,
            int maxStudentMessages,
            Instant expiresAt,
            String resolutionNotes,
            Instant resolvedAt,
            Instant createdAt,
            List<DefenseMessageResponse> messages) {}

    public record AuditLogResponse(
            UUID id,
            String actorName,
            String actorRole,
            String action,
            BigDecimal previousTotalMarks,
            BigDecimal newTotalMarks,
            String notes,
            Instant createdAt) {}

    private final DefenseThreadRepository threadRepository;
    private final DefenseMessageRepository messageRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationCriterionRepository criterionRepository;
    private final SubmissionRepository submissionRepository;
    private final AccessControlService accessControl;
    private final AuditService auditService;
    private final int windowDays;
    private final int maxStudentMessages;

    public DefenseController(
            DefenseThreadRepository threadRepository,
            DefenseMessageRepository messageRepository,
            EvaluationRepository evaluationRepository,
            EvaluationCriterionRepository criterionRepository,
            SubmissionRepository submissionRepository,
            AccessControlService accessControl,
            AuditService auditService,
            @Value("${omnigrade.defense.window-days:7}") int windowDays,
            @Value("${omnigrade.defense.max-student-messages:5}") int maxStudentMessages) {
        this.threadRepository = threadRepository;
        this.messageRepository = messageRepository;
        this.evaluationRepository = evaluationRepository;
        this.criterionRepository = criterionRepository;
        this.submissionRepository = submissionRepository;
        this.accessControl = accessControl;
        this.auditService = auditService;
        this.windowDays = windowDays;
        this.maxStudentMessages = maxStudentMessages;
    }

    @GetMapping("/defense")
    public DefenseThreadResponse getDefense(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireSubmissionAccess(submissionId, user);
        DefenseThreadEntity thread = threadRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DEFENSE_NOT_FOUND", "No defense thread opened"));
        return toResponse(thread);
    }

    @PostMapping("/defense")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public DefenseThreadResponse openDefense(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody OpenDefenseRequest req) {
        if (user.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only students can open a defense");
        }
        SubmissionEntity submission = accessControl.requireSubmissionAccess(submissionId, user);
        if (threadRepository.findBySubmissionId(submissionId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "DEFENSE_ALREADY_EXISTS", "Defense already opened for this submission");
        }
        EvaluationEntity eval = evaluationRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "NOT_EVALUATED", "Submission must be evaluated before defending"));

        Instant now = Instant.now();
        Instant expiresAt = (submission.getEvaluatedAt() != null ? submission.getEvaluatedAt() : submission.getSubmittedAt())
                .plus(windowDays, ChronoUnit.DAYS);
        if (now.isAfter(expiresAt)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DEFENSE_WINDOW_EXPIRED", "Defense window has expired");
        }

        DefenseThreadEntity thread = new DefenseThreadEntity(
                UUID.randomUUID(),
                submission,
                user,
                DefenseStatus.OPEN,
                1,
                expiresAt,
                now);
        threadRepository.save(thread);

        messageRepository.save(new DefenseMessageEntity(
                UUID.randomUUID(),
                thread,
                user,
                user.getRole().name(),
                req.criterionCode(),
                req.argument().trim(),
                now));

        auditService.record(
                submission,
                user,
                user.getRole().name(),
                "DEFENSE_OPENED",
                eval.getFinalTotalMarks(),
                eval.getFinalTotalMarks(),
                req.argument().trim());

        return toResponse(thread);
    }

    @PostMapping("/defense/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public DefenseThreadResponse postMessage(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody PostMessageRequest req) {
        accessControl.requireSubmissionAccess(submissionId, user);
        DefenseThreadEntity thread = threadRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DEFENSE_NOT_FOUND", "No defense thread opened"));

        if (thread.getStatus() == DefenseStatus.RESOLVED_APPROVED || thread.getStatus() == DefenseStatus.RESOLVED_REJECTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DEFENSE_CLOSED", "Defense thread is already resolved");
        }

        if (user.getRole() == UserRole.STUDENT) {
            if (Instant.now().isAfter(thread.getExpiresAt())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DEFENSE_WINDOW_EXPIRED", "Defense window has expired");
            }
            if (thread.getStudentMessageCount() >= maxStudentMessages) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DEFENSE_MESSAGE_LIMIT", "Maximum student defense messages reached");
            }
            thread.setStudentMessageCount(thread.getStudentMessageCount() + 1);
        } else {
            thread.setStatus(DefenseStatus.UNDER_REVIEW);
        }
        threadRepository.save(thread);

        messageRepository.save(new DefenseMessageEntity(
                UUID.randomUUID(),
                thread,
                user,
                user.getRole().name(),
                req.criterionCode(),
                req.body().trim(),
                Instant.now()));

        return toResponse(thread);
    }

    @PostMapping("/defense/resolve")
    @Transactional
    public DefenseThreadResponse resolveDefense(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody ResolveDefenseRequest req) {
        SubmissionEntity submission = accessControl.requireTeacherOwnsSubmission(submissionId, user);
        DefenseThreadEntity thread = threadRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DEFENSE_NOT_FOUND", "No defense thread opened"));
        EvaluationEntity evaluation = evaluationRepository.findBySubmissionId(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "NO_EVALUATION", "Submission has no evaluation"));

        BigDecimal previousTotal = evaluation.getFinalTotalMarks();
        BigDecimal newTotal = previousTotal;

        if (req.approved() && req.criteria() != null && !req.criteria().isEmpty()) {
            List<EvaluationCriterionEntity> criteria = criterionRepository.findByEvaluationIdOrderByOrderIndexAsc(evaluation.getId());
            Map<String, BigDecimal> overrides = req.criteria().stream()
                    .collect(Collectors.toMap(CriterionOverride::criterionCode, CriterionOverride::finalAwardedMarks, (a, b) -> b));
            BigDecimal sum = BigDecimal.ZERO;
            for (EvaluationCriterionEntity c : criteria) {
                BigDecimal updated = overrides.getOrDefault(c.getCriterionCode(), c.getFinalAwardedMarks());
                if (updated.compareTo(BigDecimal.ZERO) < 0 || updated.compareTo(c.getMaxMarks()) > 0) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MARKS", "Marks out of range for " + c.getCriterionCode());
                }
                c.setFinalAwardedMarks(updated);
                sum = sum.add(updated);
            }
            criterionRepository.saveAll(criteria);
            evaluation.setFinalTotalMarks(sum);
            evaluation.setReviewedBy(user);
            evaluation.setReviewedAt(Instant.now());
            evaluation.setNeedsManualReview(false);
            evaluationRepository.save(evaluation);
            newTotal = sum;
        }

        submission.setStatus(SubmissionStatus.FINALIZED);
        submissionRepository.save(submission);

        Instant now = Instant.now();
        thread.setStatus(req.approved() ? DefenseStatus.RESOLVED_APPROVED : DefenseStatus.RESOLVED_REJECTED);
        thread.setResolutionNotes(req.resolutionNotes());
        thread.setResolvedBy(user);
        thread.setResolvedAt(now);
        threadRepository.save(thread);

        auditService.record(
                submission,
                user,
                user.getRole().name(),
                req.approved() ? "DEFENSE_RESOLVED_APPROVED" : "DEFENSE_RESOLVED_REJECTED",
                previousTotal,
                newTotal,
                req.resolutionNotes());

        return toResponse(thread);
    }

    @GetMapping("/audit")
    public List<AuditLogResponse> getAuditHistory(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireSubmissionAccess(submissionId, user);
        return auditService.getHistory(submissionId).stream()
                .map(this::toAuditResponse)
                .toList();
    }

    private DefenseThreadResponse toResponse(DefenseThreadEntity t) {
        List<DefenseMessageResponse> msgs = messageRepository.findByThreadIdOrderByCreatedAtAsc(t.getId())
                .stream()
                .map(m -> new DefenseMessageResponse(
                        m.getId(),
                        m.getSender().getFullName(),
                        m.getSenderRole(),
                        m.getCriterionCode(),
                        m.getBody(),
                        m.getCreatedAt()))
                .toList();
        return new DefenseThreadResponse(
                t.getId(),
                t.getSubmission().getId(),
                t.getStatus(),
                t.getStudentMessageCount(),
                maxStudentMessages,
                t.getExpiresAt(),
                t.getResolutionNotes(),
                t.getResolvedAt(),
                t.getCreatedAt(),
                msgs);
    }

    private AuditLogResponse toAuditResponse(GradeAuditLogEntity a) {
        return new AuditLogResponse(
                a.getId(),
                a.getActor() != null ? a.getActor().getFullName() : "omniGrade AI",
                a.getActorRole(),
                a.getAction(),
                a.getPreviousTotalMarks(),
                a.getNewTotalMarks(),
                a.getNotes(),
                a.getCreatedAt());
    }
}
