package com.omnigrade.controller;

import com.omnigrade.controller.SubmissionController.SubmissionResponse;
import com.omnigrade.domain.EvaluationCriterionEntity;
import com.omnigrade.domain.EvaluationEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionStatus;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.EvaluationCriterionRepository;
import com.omnigrade.repository.EvaluationRepository;
import com.omnigrade.repository.SubmissionRepository;
import com.omnigrade.service.AccessControlService;
import com.omnigrade.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Transactional(readOnly = true)
public class ReviewController {

        public record CriterionOverride(
                        @NotBlank String criterionCode,
                        @NotNull @DecimalMin("0.0") BigDecimal finalAwardedMarks) {
        }

        public record ManualReviewRequest(
                        @NotEmpty @Valid List<CriterionOverride> criteria,
                        String teacherOverrideNotes) {
        }

        private final SubmissionRepository submissionRepository;
        private final EvaluationRepository evaluationRepository;
        private final EvaluationCriterionRepository criterionRepository;
        private final AccessControlService accessControl;
        private final SubmissionController submissionController;
        private final AuditService auditService;

        public ReviewController(
                        SubmissionRepository submissionRepository,
                        EvaluationRepository evaluationRepository,
                        EvaluationCriterionRepository criterionRepository,
                        AccessControlService accessControl,
                        SubmissionController submissionController,
                        AuditService auditService) {
                this.submissionRepository = submissionRepository;
                this.evaluationRepository = evaluationRepository;
                this.criterionRepository = criterionRepository;
                this.accessControl = accessControl;
                this.submissionController = submissionController;
                this.auditService = auditService;
        }

        @GetMapping("/classes/{classId}/review-queue")
        public List<SubmissionResponse> listReviewQueue(
                        @PathVariable UUID classId,
                        @AuthenticationPrincipal UserEntity user) {
                accessControl.requireTeacherOwnsClass(classId, user);
                return submissionRepository.findByAssignmentClazzIdAndStatusInOrderBySubmittedAtDesc(
                                classId,
                                List.of(SubmissionStatus.NEEDS_MANUAL_REVIEW, SubmissionStatus.EVALUATED,
                                                SubmissionStatus.FAILED))
                                .stream()
                                .map(submissionController::toResponse)
                                .toList();
        }

        @PostMapping("/submissions/{submissionId}/review")
        @Transactional
        public SubmissionResponse submitManualReview(
                        @PathVariable UUID submissionId,
                        @AuthenticationPrincipal UserEntity user,
                        @Valid @RequestBody ManualReviewRequest req) {
                SubmissionEntity submission = accessControl.requireTeacherOwnsSubmission(submissionId, user);
                EvaluationEntity evaluation = evaluationRepository.findBySubmissionId(submissionId)
                                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "NO_EVALUATION",
                                                "Submission has no AI evaluation yet"));

                List<EvaluationCriterionEntity> criteria = criterionRepository
                                .findByEvaluationIdOrderByOrderIndexAsc(evaluation.getId());
                Map<String, BigDecimal> overrides = req.criteria().stream()
                                .collect(Collectors.toMap(CriterionOverride::criterionCode,
                                                CriterionOverride::finalAwardedMarks, (a, b) -> b));

                BigDecimal total = BigDecimal.ZERO;
                for (EvaluationCriterionEntity c : criteria) {
                        BigDecimal updated = overrides.getOrDefault(c.getCriterionCode(), c.getFinalAwardedMarks());
                        if (updated.compareTo(BigDecimal.ZERO) < 0 || updated.compareTo(c.getMaxMarks()) > 0) {
                                throw new ApiException(
                                                HttpStatus.BAD_REQUEST,
                                                "INVALID_MARKS",
                                                "Marks for " + c.getCriterionCode() + " must be between 0 and "
                                                                + c.getMaxMarks());
                        }
                        c.setFinalAwardedMarks(updated);
                        total = total.add(updated);
                }
                criterionRepository.saveAll(criteria);

                BigDecimal previousTotal = evaluation.getFinalTotalMarks();
                evaluation.setFinalTotalMarks(total);
                evaluation.setNeedsManualReview(false);
                evaluation.setTeacherOverrideNotes(req.teacherOverrideNotes());
                evaluation.setReviewedBy(user);
                evaluation.setReviewedAt(Instant.now());
                evaluationRepository.save(evaluation);

                submission.setStatus(SubmissionStatus.FINALIZED);
                submissionRepository.save(submission);

                auditService.record(
                                submission,
                                user,
                                user.getRole().name(),
                                "TEACHER_MANUAL_REVIEW",
                                previousTotal,
                                total,
                                req.teacherOverrideNotes());

                return submissionController.toResponse(submission);
        }
}
