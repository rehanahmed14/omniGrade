package com.omnigrade.controller;

import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.RubricVersionEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.RubricCriterionRepository;
import com.omnigrade.repository.RubricVersionRepository;
import com.omnigrade.service.AccessControlService;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/questions/{questionId}/rubrics")
public class RubricController {

    public record CriterionInput(
            @NotBlank String criterionCode,
            @NotBlank String title,
            @NotBlank String description,
            @NotNull @DecimalMin("0.5") BigDecimal maxMarks,
            String gradingGuidance) {}

    public record CreateRubricVersionRequest(
            String notes,
            @NotEmpty @Valid List<CriterionInput> criteria) {}

    public record CriterionResponse(
            UUID id,
            int orderIndex,
            String criterionCode,
            String title,
            String description,
            BigDecimal maxMarks,
            String gradingGuidance) {}

    public record RubricVersionResponse(
            UUID id,
            UUID questionId,
            int versionNumber,
            boolean active,
            String notes,
            Instant createdAt,
            List<CriterionResponse> criteria) {}

    private final RubricVersionRepository versionRepository;
    private final RubricCriterionRepository criterionRepository;
    private final AccessControlService accessControl;

    public RubricController(
            RubricVersionRepository versionRepository,
            RubricCriterionRepository criterionRepository,
            AccessControlService accessControl) {
        this.versionRepository = versionRepository;
        this.criterionRepository = criterionRepository;
        this.accessControl = accessControl;
    }

    @GetMapping
    public List<RubricVersionResponse> listVersions(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireQuestionAccess(questionId, user);
        return versionRepository.findByQuestionIdOrderByVersionNumberDesc(questionId)
                .stream().map(this::toResponse).toList();
    }

    @GetMapping("/active")
    public RubricVersionResponse getActive(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireQuestionAccess(questionId, user);
        RubricVersionEntity active = versionRepository.findByQuestionIdAndActiveTrue(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RUBRIC_NOT_FOUND", "No active rubric for this question"));
        return toResponse(active);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public RubricVersionResponse createVersion(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody CreateRubricVersionRequest req) {
        QuestionEntity question = accessControl.requireTeacherOwnsQuestion(questionId, user);

        BigDecimal sum = req.criteria().stream()
                .map(CriterionInput::maxMarks)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(question.getMaxMarks()) != 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "RUBRIC_TOTAL_MISMATCH",
                    "Sum of criterion maxMarks (" + sum + ") must equal question maxMarks (" + question.getMaxMarks() + ")");
        }

        versionRepository.findByQuestionIdAndActiveTrue(questionId).ifPresent(prev -> {
            prev.setActive(false);
            versionRepository.save(prev);
        });

        int nextVersion = versionRepository.findTopByQuestionIdOrderByVersionNumberDesc(questionId)
                .map(v -> v.getVersionNumber() + 1)
                .orElse(1);

        RubricVersionEntity version = new RubricVersionEntity(
                UUID.randomUUID(),
                question,
                nextVersion,
                true,
                req.notes(),
                Instant.now());
        versionRepository.save(version);

        List<RubricCriterionEntity> savedCriteria = new ArrayList<>();
        for (int i = 0; i < req.criteria().size(); i++) {
            CriterionInput c = req.criteria().get(i);
            RubricCriterionEntity entity = new RubricCriterionEntity(
                    UUID.randomUUID(),
                    version,
                    i + 1,
                    c.criterionCode().trim(),
                    c.title().trim(),
                    c.description().trim(),
                    c.maxMarks(),
                    c.gradingGuidance());
            savedCriteria.add(criterionRepository.save(entity));
        }

        return toResponse(version, savedCriteria);
    }

    @PostMapping("/{versionNumber}/activate")
    @Transactional
    public RubricVersionResponse activateVersion(
            @PathVariable UUID questionId,
            @PathVariable int versionNumber,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireTeacherOwnsQuestion(questionId, user);
        List<RubricVersionEntity> all = versionRepository.findByQuestionIdOrderByVersionNumberDesc(questionId);
        RubricVersionEntity target = all.stream()
                .filter(v -> v.getVersionNumber() == versionNumber)
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RUBRIC_VERSION_NOT_FOUND", "Rubric version not found"));

        for (RubricVersionEntity v : all) {
            v.setActive(v.getId().equals(target.getId()));
        }
        versionRepository.saveAll(all);
        return toResponse(target);
    }

    private RubricVersionResponse toResponse(RubricVersionEntity version) {
        List<RubricCriterionEntity> criteria = criterionRepository.findByRubricVersionIdOrderByOrderIndexAsc(version.getId());
        return toResponse(version, criteria);
    }

    private RubricVersionResponse toResponse(RubricVersionEntity version, List<RubricCriterionEntity> criteria) {
        return new RubricVersionResponse(
                version.getId(),
                version.getQuestion().getId(),
                version.getVersionNumber(),
                version.isActive(),
                version.getNotes(),
                version.getCreatedAt(),
                criteria.stream()
                        .map(c -> new CriterionResponse(
                                c.getId(),
                                c.getOrderIndex(),
                                c.getCriterionCode(),
                                c.getTitle(),
                                c.getDescription(),
                                c.getMaxMarks(),
                                c.getGradingGuidance()))
                        .toList());
    }
}
