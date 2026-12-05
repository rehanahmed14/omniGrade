package com.omnigrade.controller;

import com.omnigrade.domain.AssignmentEntity;
import com.omnigrade.domain.DefenseStatus;
import com.omnigrade.domain.EvaluationEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionStatus;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.repository.AssignmentRepository;
import com.omnigrade.repository.ClassEnrollmentRepository;
import com.omnigrade.repository.DefenseThreadRepository;
import com.omnigrade.repository.EvaluationRepository;
import com.omnigrade.repository.SubmissionRepository;
import com.omnigrade.service.AccessControlService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/classes/{classId}")
@Transactional(readOnly = true)
public class AnalyticsController {

    public record ClassAnalyticsResponse(
            UUID classId,
            int enrolledStudents,
            int totalAssignments,
            int totalSubmissions,
            int finalizedSubmissions,
            int pendingManualReview,
            int openDefenses,
            BigDecimal averageScorePct) {}

    private final ClassEnrollmentRepository enrollmentRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final EvaluationRepository evaluationRepository;
    private final DefenseThreadRepository defenseRepository;
    private final AccessControlService accessControl;

    public AnalyticsController(
            ClassEnrollmentRepository enrollmentRepository,
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            EvaluationRepository evaluationRepository,
            DefenseThreadRepository defenseRepository,
            AccessControlService accessControl) {
        this.enrollmentRepository = enrollmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.evaluationRepository = evaluationRepository;
        this.defenseRepository = defenseRepository;
        this.accessControl = accessControl;
    }

    @GetMapping("/analytics")
    public ClassAnalyticsResponse getAnalytics(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireTeacherOwnsClass(classId, user);
        int enrolled = enrollmentRepository.findByClazzIdOrderByEnrolledAtAsc(classId).size();
        List<AssignmentEntity> assignments = assignmentRepository.findByClazzIdOrderByCreatedAtDesc(classId);

        int totalSubmissions = 0;
        int finalized = 0;
        int manualReview = 0;
        int openDefenses = 0;
        BigDecimal totalPct = BigDecimal.ZERO;
        int gradedCount = 0;

        for (AssignmentEntity a : assignments) {
            List<SubmissionEntity> subs = submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(a.getId());
            totalSubmissions += subs.size();
            for (SubmissionEntity s : subs) {
                if (s.getStatus() == SubmissionStatus.FINALIZED) finalized++;
                if (s.getStatus() == SubmissionStatus.NEEDS_MANUAL_REVIEW) manualReview++;
                var def = defenseRepository.findBySubmissionId(s.getId()).orElse(null);
                if (def != null && (def.getStatus() == DefenseStatus.OPEN || def.getStatus() == DefenseStatus.UNDER_REVIEW)) {
                    openDefenses++;
                }
                EvaluationEntity eval = evaluationRepository.findBySubmissionId(s.getId()).orElse(null);
                if (eval != null && eval.getMaxMarks().compareTo(BigDecimal.ZERO) > 0) {
                    totalPct = totalPct.add(
                            eval.getFinalTotalMarks()
                                    .multiply(BigDecimal.valueOf(100))
                                    .divide(eval.getMaxMarks(), 2, RoundingMode.HALF_UP));
                    gradedCount++;
                }
            }
        }

        BigDecimal avgPct = gradedCount > 0
                ? totalPct.divide(BigDecimal.valueOf(gradedCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new ClassAnalyticsResponse(
                classId, enrolled, assignments.size(), totalSubmissions, finalized, manualReview, openDefenses, avgPct);
    }

    @GetMapping("/gradebook.csv")
    public ResponseEntity<String> exportGradebookCsv(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserEntity user) {
        accessControl.requireTeacherOwnsClass(classId, user);
        List<AssignmentEntity> assignments = assignmentRepository.findByClazzIdOrderByCreatedAtDesc(classId);

        StringBuilder csv = new StringBuilder();
        csv.append("Assignment,Question,StudentName,StudentEmail,Status,AITotalMarks,FinalTotalMarks,MaxMarks\n");
        for (AssignmentEntity a : assignments) {
            for (SubmissionEntity s : submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(a.getId())) {
                EvaluationEntity eval = evaluationRepository.findBySubmissionId(s.getId()).orElse(null);
                csv.append(escapeCsv(a.getTitle())).append(',')
                        .append(escapeCsv(s.getQuestion().getTitle())).append(',')
                        .append(escapeCsv(s.getStudent().getFullName())).append(',')
                        .append(escapeCsv(s.getStudent().getEmail())).append(',')
                        .append(s.getStatus().name()).append(',')
                        .append(eval != null ? eval.getAiTotalMarks() : "").append(',')
                        .append(eval != null ? eval.getFinalTotalMarks() : "").append(',')
                        .append(s.getQuestion().getMaxMarks()).append('\n');
            }
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"omnigrade-gradebook.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.toString());
    }

    private String escapeCsv(String val) {
        if (val == null) return "";
        String escaped = val.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
