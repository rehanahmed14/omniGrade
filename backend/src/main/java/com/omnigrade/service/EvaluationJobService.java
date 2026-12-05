package com.omnigrade.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.EvaluationCriterionEntity;
import com.omnigrade.domain.EvaluationEntity;
import com.omnigrade.domain.EvaluationJobEntity;
import com.omnigrade.domain.EvaluationJobStatus;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionFileEntity;
import com.omnigrade.domain.SubmissionStatus;
import com.omnigrade.repository.EvaluationCriterionRepository;
import com.omnigrade.repository.EvaluationJobRepository;
import com.omnigrade.repository.EvaluationRepository;
import com.omnigrade.repository.RubricCriterionRepository;
import com.omnigrade.repository.SubmissionFileRepository;
import com.omnigrade.repository.SubmissionRepository;
import com.omnigrade.service.VisionEvaluator.CriterionScore;
import com.omnigrade.service.VisionEvaluator.EvaluationOutput;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluationJobService {

    private final EvaluationJobRepository jobRepository;
    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository fileRepository;
    private final RubricCriterionRepository rubricCriterionRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationCriterionRepository evaluationCriterionRepository;
    private final VisionEvaluator visionEvaluator;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final BigDecimal confidenceThreshold;

    public EvaluationJobService(
            EvaluationJobRepository jobRepository,
            SubmissionRepository submissionRepository,
            SubmissionFileRepository fileRepository,
            RubricCriterionRepository rubricCriterionRepository,
            EvaluationRepository evaluationRepository,
            EvaluationCriterionRepository evaluationCriterionRepository,
            VisionEvaluator visionEvaluator,
            ObjectMapper objectMapper,
            AuditService auditService,
            @Value("${omnigrade.ai.manual-review-confidence-threshold:0.70}") BigDecimal confidenceThreshold) {
        this.jobRepository = jobRepository;
        this.submissionRepository = submissionRepository;
        this.fileRepository = fileRepository;
        this.rubricCriterionRepository = rubricCriterionRepository;
        this.evaluationRepository = evaluationRepository;
        this.evaluationCriterionRepository = evaluationCriterionRepository;
        this.visionEvaluator = visionEvaluator;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
        this.confidenceThreshold = confidenceThreshold;
    }

    @Async
    @Transactional
    public void processJobAsync(UUID jobId) {
        EvaluationJobEntity job = jobRepository.findById(jobId).orElse(null);
        if (job == null) return;

        SubmissionEntity submission = job.getSubmission();
        job.setStatus(EvaluationJobStatus.RUNNING);
        job.setAttempts(job.getAttempts() + 1);
        job.setUpdatedAt(Instant.now());
        jobRepository.save(job);

        submission.setStatus(SubmissionStatus.EVALUATING);
        submissionRepository.save(submission);

        try {
            List<RubricCriterionEntity> rubricCriteria =
                    rubricCriterionRepository.findByRubricVersionIdOrderByOrderIndexAsc(submission.getRubricVersion().getId());
            List<SubmissionFileEntity> files =
                    fileRepository.findBySubmissionIdOrderByUploadedAtAsc(submission.getId());

            EvaluationOutput output = visionEvaluator.evaluate(submission.getQuestion(), rubricCriteria, files);
            Map<String, CriterionScore> scoreMap = output.criteria().stream()
                    .collect(Collectors.toMap(CriterionScore::criterionCode, s -> s, (a, b) -> a));

            BigDecimal recalculatedTotal = BigDecimal.ZERO;
            boolean needsManualReview = output.needsManualReview()
                    || output.overallConfidence().compareTo(confidenceThreshold) < 0
                    || "POOR".equalsIgnoreCase(output.imageQuality())
                    || "UNREADABLE".equalsIgnoreCase(output.imageQuality());

            StringBuilder reviewReasons = new StringBuilder();
            if (output.manualReviewReason() != null && !output.manualReviewReason().isBlank()) {
                reviewReasons.append(output.manualReviewReason());
            }
            if (output.overallConfidence().compareTo(confidenceThreshold) < 0) {
                if (!reviewReasons.isEmpty()) reviewReasons.append("; ");
                reviewReasons.append("Overall confidence below threshold (").append(output.overallConfidence()).append(")");
            }
            if ("POOR".equalsIgnoreCase(output.imageQuality()) || "UNREADABLE".equalsIgnoreCase(output.imageQuality())) {
                if (!reviewReasons.isEmpty()) reviewReasons.append("; ");
                reviewReasons.append("Image quality flagged as ").append(output.imageQuality());
            }

            EvaluationEntity existing = evaluationRepository.findBySubmissionId(submission.getId()).orElse(null);
            if (existing != null) {
                evaluationCriterionRepository.deleteAll(
                        evaluationCriterionRepository.findByEvaluationIdOrderByOrderIndexAsc(existing.getId()));
                evaluationRepository.delete(existing);
            }

            List<EvaluationCriterionEntity> criterionEntities = new ArrayList<>();
            for (RubricCriterionEntity rc : rubricCriteria) {
                CriterionScore cs = scoreMap.get(rc.getCriterionCode());
                if (cs == null) {
                    throw new IllegalStateException("AI response missing criterionCode: " + rc.getCriterionCode());
                }
                BigDecimal awarded = cs.awardedMarks().setScale(2, RoundingMode.HALF_UP);
                if (awarded.compareTo(BigDecimal.ZERO) < 0 || awarded.compareTo(rc.getMaxMarks()) > 0) {
                    throw new IllegalStateException("AI awardedMarks out of range for " + rc.getCriterionCode());
                }
                if (cs.confidence().compareTo(confidenceThreshold) < 0) {
                    needsManualReview = true;
                }
                recalculatedTotal = recalculatedTotal.add(awarded);
            }

            EvaluationEntity evaluation = new EvaluationEntity(
                    UUID.randomUUID(),
                    submission,
                    submission.getRubricVersion(),
                    output.provider(),
                    output.model(),
                    output.promptVersion(),
                    recalculatedTotal,
                    recalculatedTotal,
                    submission.getQuestion().getMaxMarks(),
                    output.overallConfidence(),
                    needsManualReview,
                    reviewReasons.isEmpty() ? null : reviewReasons.toString(),
                    output.visualSummary(),
                    Instant.now());
            evaluationRepository.save(evaluation);

            for (RubricCriterionEntity rc : rubricCriteria) {
                CriterionScore cs = scoreMap.get(rc.getCriterionCode());
                BigDecimal awarded = cs.awardedMarks().setScale(2, RoundingMode.HALF_UP);
                String evidenceJson = objectMapper.writeValueAsString(cs.evidence());
                criterionEntities.add(new EvaluationCriterionEntity(
                        UUID.randomUUID(),
                        evaluation,
                        rc.getOrderIndex(),
                        rc.getCriterionCode(),
                        rc.getTitle(),
                        rc.getMaxMarks(),
                        awarded,
                        awarded,
                        cs.confidence(),
                        cs.feedback(),
                        evidenceJson));
            }
            evaluationCriterionRepository.saveAll(criterionEntities);

            submission.setStatus(needsManualReview ? SubmissionStatus.NEEDS_MANUAL_REVIEW : SubmissionStatus.EVALUATED);
            submission.setEvaluatedAt(Instant.now());
            submissionRepository.save(submission);

            job.setStatus(EvaluationJobStatus.COMPLETED);
            job.setErrorMessage(null);
            job.setUpdatedAt(Instant.now());
            jobRepository.save(job);

            auditService.record(
                    submission,
                    null,
                    "AI_SYSTEM",
                    "AI_EVALUATED",
                    null,
                    recalculatedTotal,
                    "Model " + output.model() + " (" + output.promptVersion() + "), needsManualReview=" + needsManualReview);
        } catch (Exception exc) {
            submission.setStatus(SubmissionStatus.FAILED);
            submissionRepository.save(submission);

            job.setStatus(EvaluationJobStatus.FAILED);
            job.setErrorMessage(exc.getMessage());
            job.setUpdatedAt(Instant.now());
            jobRepository.save(job);
        }
    }
}
