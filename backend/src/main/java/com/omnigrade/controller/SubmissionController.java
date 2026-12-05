package com.omnigrade.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.EvaluationCriterionEntity;
import com.omnigrade.domain.EvaluationEntity;
import com.omnigrade.domain.EvaluationJobEntity;
import com.omnigrade.domain.EvaluationJobStatus;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricVersionEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionFileEntity;
import com.omnigrade.domain.SubmissionStatus;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.EvaluationCriterionRepository;
import com.omnigrade.repository.EvaluationJobRepository;
import com.omnigrade.repository.EvaluationRepository;
import com.omnigrade.repository.RubricVersionRepository;
import com.omnigrade.repository.SubmissionFileRepository;
import com.omnigrade.repository.SubmissionRepository;
import com.omnigrade.service.AccessControlService;
import com.omnigrade.service.EvaluationJobService;
import com.omnigrade.service.LocalStorageService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@Transactional(readOnly = true)
public class SubmissionController {

    public record SubmissionFileResponse(
            UUID id,
            String originalFilename,
            String contentType,
            long sizeBytes,
            Instant uploadedAt) {}

    public record EvaluationCriterionResponse(
            UUID id,
            int orderIndex,
            String criterionCode,
            String title,
            BigDecimal maxMarks,
            BigDecimal aiAwardedMarks,
            BigDecimal finalAwardedMarks,
            BigDecimal confidence,
            String feedback,
            List<String> evidence) {}

    public record EvaluationResponse(
            UUID id,
            String provider,
            String model,
            String promptVersion,
            BigDecimal aiTotalMarks,
            BigDecimal finalTotalMarks,
            BigDecimal maxMarks,
            BigDecimal overallConfidence,
            boolean needsManualReview,
            String manualReviewReason,
            String visualSummary,
            String teacherOverrideNotes,
            Instant reviewedAt,
            List<EvaluationCriterionResponse> criteria) {}

    public record SubmissionResponse(
            UUID id,
            UUID assignmentId,
            UUID questionId,
            String questionTitle,
            UUID studentId,
            String studentName,
            int rubricVersionNumber,
            SubmissionStatus status,
            String notes,
            Instant submittedAt,
            Instant evaluatedAt,
            String jobStatus,
            String jobError,
            List<SubmissionFileResponse> files,
            EvaluationResponse evaluation) {}

    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository fileRepository;
    private final RubricVersionRepository rubricVersionRepository;
    private final EvaluationJobRepository jobRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationCriterionRepository evaluationCriterionRepository;
    private final LocalStorageService storageService;
    private final EvaluationJobService evaluationJobService;
    private final AccessControlService accessControl;
    private final ObjectMapper objectMapper;

    public SubmissionController(
            SubmissionRepository submissionRepository,
            SubmissionFileRepository fileRepository,
            RubricVersionRepository rubricVersionRepository,
            EvaluationJobRepository jobRepository,
            EvaluationRepository evaluationRepository,
            EvaluationCriterionRepository evaluationCriterionRepository,
            LocalStorageService storageService,
            EvaluationJobService evaluationJobService,
            AccessControlService accessControl,
            ObjectMapper objectMapper) {
        this.submissionRepository = submissionRepository;
        this.fileRepository = fileRepository;
        this.rubricVersionRepository = rubricVersionRepository;
        this.jobRepository = jobRepository;
        this.evaluationRepository = evaluationRepository;
        this.evaluationCriterionRepository = evaluationCriterionRepository;
        this.storageService = storageService;
        this.evaluationJobService = evaluationJobService;
        this.accessControl = accessControl;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/questions/{questionId}/submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public SubmissionResponse createSubmission(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal UserEntity user,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "notes", required = false) String notes) {
        if (user.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only students can submit answers");
        }
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILES_REQUIRED", "At least one answer file is required");
        }

        QuestionEntity question = accessControl.requireQuestionAccess(questionId, user);
        RubricVersionEntity activeRubric = rubricVersionRepository.findByQuestionIdAndActiveTrue(questionId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "NO_ACTIVE_RUBRIC",
                        "Teacher must publish an active rubric before submissions are accepted"));

        UUID submissionId = UUID.randomUUID();
        Instant now = Instant.now();
        SubmissionEntity submission = new SubmissionEntity(
                submissionId,
                question.getAssignment(),
                question,
                user,
                activeRubric,
                SubmissionStatus.SUBMITTED,
                notes,
                now);
        submissionRepository.save(submission);

        for (MultipartFile mf : files) {
            String path = storageService.store(submissionId, mf);
            fileRepository.save(new SubmissionFileEntity(
                    UUID.randomUUID(),
                    submission,
                    mf.getOriginalFilename() != null ? mf.getOriginalFilename() : "upload",
                    mf.getContentType() != null ? mf.getContentType() : "application/octet-stream",
                    mf.getSize(),
                    path,
                    now));
        }

        return queueAndRespond(submission, now);
    }

    private SubmissionResponse queueAndRespond(SubmissionEntity submission, Instant now) {
        EvaluationJobEntity job = new EvaluationJobEntity(
                UUID.randomUUID(),
                submission,
                EvaluationJobStatus.QUEUED,
                0,
                now,
                now);
        jobRepository.save(job);
        triggerAfterCommit(job.getId());
        return toResponse(submission);
    }

    @GetMapping("/assignments/{assignmentId}/submissions")
    public List<SubmissionResponse> listSubmissions(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireAssignmentAccess(assignmentId, user);
        List<SubmissionEntity> items = user.getRole() == UserRole.TEACHER
                ? submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId)
                : submissionRepository.findByAssignmentIdAndStudentIdOrderBySubmittedAtDesc(assignmentId, user.getId());
        return items.stream().map(this::toResponse).toList();
    }

    @GetMapping("/submissions/{submissionId}")
    public SubmissionResponse getSubmission(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user) {
        return toResponse(accessControl.requireSubmissionAccess(submissionId, user));
    }

    @GetMapping("/submissions/{submissionId}/files/{fileId}")
    public ResponseEntity<Resource> downloadFile(
            @PathVariable UUID submissionId,
            @PathVariable UUID fileId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireSubmissionAccess(submissionId, user);
        SubmissionFileEntity file = fileRepository.findById(fileId)
                .filter(f -> f.getSubmission().getId().equals(submissionId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "File not found"));
        Resource resource = storageService.loadAsResource(file.getStoragePath());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getOriginalFilename() + "\"")
                .body(resource);
    }

    @PostMapping("/submissions/{submissionId}/evaluate")
    @Transactional
    public SubmissionResponse retriggerEvaluation(
            @PathVariable UUID submissionId,
            @AuthenticationPrincipal UserEntity user) {
        SubmissionEntity submission = accessControl.requireSubmissionAccess(submissionId, user);
        return queueAndRespond(submission, Instant.now());
    }

    private void triggerAfterCommit(UUID jobId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evaluationJobService.processJobAsync(jobId);
                }
            });
        } else {
            evaluationJobService.processJobAsync(jobId);
        }
    }

    public SubmissionResponse toResponse(SubmissionEntity s) {
        List<SubmissionFileResponse> files = fileRepository.findBySubmissionIdOrderByUploadedAtAsc(s.getId())
                .stream()
                .map(f -> new SubmissionFileResponse(
                        f.getId(), f.getOriginalFilename(), f.getContentType(), f.getSizeBytes(), f.getUploadedAt()))
                .toList();

        EvaluationJobEntity latestJob = jobRepository.findTopBySubmissionIdOrderByCreatedAtDesc(s.getId()).orElse(null);
        EvaluationEntity eval = evaluationRepository.findBySubmissionId(s.getId()).orElse(null);

        EvaluationResponse evalResp = null;
        if (eval != null) {
            List<EvaluationCriterionEntity> criteria =
                    evaluationCriterionRepository.findByEvaluationIdOrderByOrderIndexAsc(eval.getId());
            evalResp = new EvaluationResponse(
                    eval.getId(),
                    eval.getProvider(),
                    eval.getModel(),
                    eval.getPromptVersion(),
                    eval.getAiTotalMarks(),
                    eval.getFinalTotalMarks(),
                    eval.getMaxMarks(),
                    eval.getOverallConfidence(),
                    eval.isNeedsManualReview(),
                    eval.getManualReviewReason(),
                    eval.getVisualSummary(),
                    eval.getTeacherOverrideNotes(),
                    eval.getReviewedAt(),
                    criteria.stream().map(this::toCriterionResponse).toList());
        }

        return new SubmissionResponse(
                s.getId(),
                s.getAssignment().getId(),
                s.getQuestion().getId(),
                s.getQuestion().getTitle(),
                s.getStudent().getId(),
                s.getStudent().getFullName(),
                s.getRubricVersion().getVersionNumber(),
                s.getStatus(),
                s.getNotes(),
                s.getSubmittedAt(),
                s.getEvaluatedAt(),
                latestJob != null ? latestJob.getStatus().name() : null,
                latestJob != null ? latestJob.getErrorMessage() : null,
                files,
                evalResp);
    }

    private EvaluationCriterionResponse toCriterionResponse(EvaluationCriterionEntity c) {
        List<String> evidence;
        try {
            evidence = objectMapper.readValue(c.getEvidenceJson(), new TypeReference<>() {});
        } catch (Exception e) {
            evidence = List.of();
        }
        return new EvaluationCriterionResponse(
                c.getId(),
                c.getOrderIndex(),
                c.getCriterionCode(),
                c.getTitle(),
                c.getMaxMarks(),
                c.getAiAwardedMarks(),
                c.getFinalAwardedMarks(),
                c.getConfidence(),
                c.getFeedback(),
                evidence);
    }
}
