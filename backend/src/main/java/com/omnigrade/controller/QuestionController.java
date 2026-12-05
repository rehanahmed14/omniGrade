package com.omnigrade.controller;

import com.omnigrade.domain.AssignmentEntity;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.QuestionType;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.RubricVersionEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.QuestionRepository;
import com.omnigrade.repository.RubricCriterionRepository;
import com.omnigrade.repository.RubricVersionRepository;
import com.omnigrade.service.AccessControlService;
import com.omnigrade.service.QuestionPaperExtractor;
import com.omnigrade.service.QuestionPaperExtractor.ExtractedCriterion;
import com.omnigrade.service.QuestionPaperExtractor.ExtractedQuestion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@Transactional(readOnly = true)
public class QuestionController {

    public record CreateQuestionRequest(
            @Min(1) Integer orderIndex,
            @NotBlank String title,
            @NotBlank String promptText,
            @NotNull QuestionType questionType,
            @NotNull @DecimalMin("0.5") BigDecimal maxMarks) {}

    public record QuestionResponse(
            UUID id,
            UUID assignmentId,
            int orderIndex,
            String title,
            String promptText,
            QuestionType questionType,
            BigDecimal maxMarks,
            Instant createdAt) {}

    private final QuestionRepository questionRepository;
    private final RubricVersionRepository rubricVersionRepository;
    private final RubricCriterionRepository rubricCriterionRepository;
    private final QuestionPaperExtractor paperExtractor;
    private final AccessControlService accessControl;

    public QuestionController(
            QuestionRepository questionRepository,
            RubricVersionRepository rubricVersionRepository,
            RubricCriterionRepository rubricCriterionRepository,
            QuestionPaperExtractor paperExtractor,
            AccessControlService accessControl) {
        this.questionRepository = questionRepository;
        this.rubricVersionRepository = rubricVersionRepository;
        this.rubricCriterionRepository = rubricCriterionRepository;
        this.paperExtractor = paperExtractor;
        this.accessControl = accessControl;
    }

    @GetMapping("/assignments/{assignmentId}/questions")
    public List<QuestionResponse> listQuestions(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireAssignmentAccess(assignmentId, user);
        return questionRepository.findByAssignmentIdOrderByOrderIndexAsc(assignmentId)
                .stream().map(this::toResponse).toList();
    }

    @PostMapping("/assignments/{assignmentId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public QuestionResponse createQuestion(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody CreateQuestionRequest req) {
        AssignmentEntity assignment = accessControl.requireTeacherOwnsAssignment(assignmentId, user);
        int nextOrder = req.orderIndex() != null
                ? req.orderIndex()
                : questionRepository.findByAssignmentIdOrderByOrderIndexAsc(assignmentId).size() + 1;
        QuestionEntity question = new QuestionEntity(
                UUID.randomUUID(),
                assignment,
                nextOrder,
                req.title().trim(),
                req.promptText().trim(),
                req.questionType(),
                req.maxMarks(),
                Instant.now());
        questionRepository.save(question);
        return toResponse(question);
    }

    @PostMapping(value = "/assignments/{assignmentId}/extract-paper", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public List<QuestionResponse> extractFromPaper(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserEntity user,
            @RequestParam("file") MultipartFile file) {
        AssignmentEntity assignment = accessControl.requireTeacherOwnsAssignment(assignmentId, user);
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Question paper file is required");
        }
        String contentType = file.getContentType() != null ? file.getContentType() : "image/png";
        List<ExtractedQuestion> extracted;
        try {
            extracted = paperExtractor.extractFromPaper(file.getBytes(), contentType);
        } catch (Exception exc) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EXTRACTION_FAILED", exc.getMessage());
        }

        int nextOrder = questionRepository.findByAssignmentIdOrderByOrderIndexAsc(assignmentId).size() + 1;
        List<QuestionResponse> created = new ArrayList<>();
        Instant now = Instant.now();

        for (ExtractedQuestion eq : extracted) {
            QuestionEntity q = questionRepository.save(new QuestionEntity(
                    UUID.randomUUID(),
                    assignment,
                    nextOrder++,
                    eq.title(),
                    eq.promptText(),
                    eq.questionType(),
                    eq.maxMarks(),
                    now));

            RubricVersionEntity rv = rubricVersionRepository.save(new RubricVersionEntity(
                    UUID.randomUUID(),
                    q,
                    1,
                    true,
                    "Auto-generated from question paper",
                    now));

            int cIdx = 1;
            for (ExtractedCriterion ec : eq.criteria()) {
                rubricCriterionRepository.save(new RubricCriterionEntity(
                        UUID.randomUUID(),
                        rv,
                        cIdx++,
                        ec.criterionCode(),
                        ec.title(),
                        ec.description(),
                        ec.maxMarks(),
                        null));
            }
            created.add(toResponse(q));
        }
        return created;
    }

    @GetMapping("/questions/{questionId}")
    public QuestionResponse getQuestion(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal UserEntity user) {
        return toResponse(accessControl.requireQuestionAccess(questionId, user));
    }

    private QuestionResponse toResponse(QuestionEntity q) {
        return new QuestionResponse(
                q.getId(),
                q.getAssignment().getId(),
                q.getOrderIndex(),
                q.getTitle(),
                q.getPromptText(),
                q.getQuestionType(),
                q.getMaxMarks(),
                q.getCreatedAt());
    }
}
