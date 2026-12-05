package com.omnigrade.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.PracticeAttemptEntity;
import com.omnigrade.domain.PracticeSessionEntity;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.RubricVersionEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.PracticeAttemptRepository;
import com.omnigrade.repository.PracticeSessionRepository;
import com.omnigrade.repository.RubricCriterionRepository;
import com.omnigrade.repository.RubricVersionRepository;
import com.omnigrade.service.AccessControlService;
import com.omnigrade.service.SocraticTutor;
import com.omnigrade.service.SocraticTutor.SocraticFeedback;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
@RequestMapping("/api/v1")
@Transactional(readOnly = true)
public class PracticeController {

    public record PracticeAttemptRequest(@NotBlank String studentAnswerText) {}

    public record PracticeAttemptResponse(
            UUID id,
            int attemptNumber,
            String studentAnswerText,
            String socraticHint,
            List<String> misconceptions,
            String readinessLevel,
            Instant createdAt) {}

    public record PracticeSessionResponse(
            UUID id,
            UUID questionId,
            String questionTitle,
            String status,
            int attemptCount,
            List<PracticeAttemptResponse> attempts) {}

    private final PracticeSessionRepository sessionRepository;
    private final PracticeAttemptRepository attemptRepository;
    private final RubricVersionRepository rubricVersionRepository;
    private final RubricCriterionRepository rubricCriterionRepository;
    private final AccessControlService accessControl;
    private final SocraticTutor socraticTutor;
    private final ObjectMapper objectMapper;

    public PracticeController(
            PracticeSessionRepository sessionRepository,
            PracticeAttemptRepository attemptRepository,
            RubricVersionRepository rubricVersionRepository,
            RubricCriterionRepository rubricCriterionRepository,
            AccessControlService accessControl,
            SocraticTutor socraticTutor,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.attemptRepository = attemptRepository;
        this.rubricVersionRepository = rubricVersionRepository;
        this.rubricCriterionRepository = rubricCriterionRepository;
        this.accessControl = accessControl;
        this.socraticTutor = socraticTutor;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/questions/{questionId}/practice")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public PracticeSessionResponse startOrGetSession(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal UserEntity user) {
        if (user.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Practice Lab is for students");
        }
        QuestionEntity question = accessControl.requireQuestionAccess(questionId, user);
        PracticeSessionEntity session = sessionRepository.findByQuestionIdAndStudentId(questionId, user.getId())
                .orElseGet(() -> {
                    Instant now = Instant.now();
                    return sessionRepository.save(new PracticeSessionEntity(
                            UUID.randomUUID(), question, user, "ACTIVE", 0, now, now));
                });
        return toResponse(session);
    }

    @GetMapping("/practice/{sessionId}")
    public PracticeSessionResponse getSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal UserEntity user) {
        PracticeSessionEntity session = requireSessionOwner(sessionId, user);
        return toResponse(session);
    }

    @PostMapping("/practice/{sessionId}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public PracticeSessionResponse submitAttempt(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody PracticeAttemptRequest req) {
        PracticeSessionEntity session = requireSessionOwner(sessionId, user);
        List<PracticeAttemptEntity> prior = attemptRepository.findBySessionIdOrderByAttemptNumberAsc(sessionId);

        List<RubricCriterionEntity> criteria = rubricVersionRepository
                .findByQuestionIdAndActiveTrue(session.getQuestion().getId())
                .map(RubricVersionEntity::getId)
                .map(rubricCriterionRepository::findByRubricVersionIdOrderByOrderIndexAsc)
                .orElse(List.of());

        SocraticFeedback feedback = socraticTutor.guide(
                session.getQuestion(), criteria, prior, req.studentAnswerText().trim());

        int nextAttempt = prior.size() + 1;
        Instant now = Instant.now();
        String misconceptionsJson;
        try {
            misconceptionsJson = objectMapper.writeValueAsString(feedback.misconceptions());
        } catch (Exception e) {
            misconceptionsJson = "[]";
        }

        attemptRepository.save(new PracticeAttemptEntity(
                UUID.randomUUID(),
                session,
                nextAttempt,
                req.studentAnswerText().trim(),
                feedback.socraticHint(),
                misconceptionsJson,
                feedback.readinessLevel(),
                now));

        session.setAttemptCount(nextAttempt);
        if ("READY".equalsIgnoreCase(feedback.readinessLevel())) {
            session.setStatus("COMPLETED");
        }
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        return toResponse(session);
    }

    private PracticeSessionEntity requireSessionOwner(UUID sessionId, UserEntity user) {
        PracticeSessionEntity session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRACTICE_SESSION_NOT_FOUND", "Practice session not found"));
        if (!session.getStudent().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You can only access your own practice session");
        }
        return session;
    }

    private PracticeSessionResponse toResponse(PracticeSessionEntity s) {
        List<PracticeAttemptResponse> attempts = attemptRepository.findBySessionIdOrderByAttemptNumberAsc(s.getId())
                .stream()
                .map(a -> {
                    List<String> misc;
                    try {
                        misc = objectMapper.readValue(a.getMisconceptionsJson(), new TypeReference<>() {});
                    } catch (Exception e) {
                        misc = List.of();
                    }
                    return new PracticeAttemptResponse(
                            a.getId(),
                            a.getAttemptNumber(),
                            a.getStudentAnswerText(),
                            a.getSocraticHint(),
                            misc,
                            a.getReadinessLevel(),
                            a.getCreatedAt());
                })
                .toList();
        return new PracticeSessionResponse(
                s.getId(),
                s.getQuestion().getId(),
                s.getQuestion().getTitle(),
                s.getStatus(),
                s.getAttemptCount(),
                attempts);
    }
}
