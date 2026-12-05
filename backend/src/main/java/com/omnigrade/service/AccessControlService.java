package com.omnigrade.service;

import com.omnigrade.domain.AssignmentEntity;
import com.omnigrade.domain.ClassEntity;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.exception.ApiException;
import com.omnigrade.repository.AssignmentRepository;
import com.omnigrade.repository.ClassEnrollmentRepository;
import com.omnigrade.repository.ClassRepository;
import com.omnigrade.repository.QuestionRepository;
import com.omnigrade.repository.SubmissionRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AccessControlService {

    private final ClassRepository classRepository;
    private final ClassEnrollmentRepository enrollmentRepository;
    private final AssignmentRepository assignmentRepository;
    private final QuestionRepository questionRepository;
    private final SubmissionRepository submissionRepository;

    public AccessControlService(
            ClassRepository classRepository,
            ClassEnrollmentRepository enrollmentRepository,
            AssignmentRepository assignmentRepository,
            QuestionRepository questionRepository,
            SubmissionRepository submissionRepository) {
        this.classRepository = classRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.questionRepository = questionRepository;
        this.submissionRepository = submissionRepository;
    }

    public ClassEntity requireClassAccess(UUID classId, UserEntity user) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CLASS_NOT_FOUND", "Class not found"));
        if (user.getRole() == UserRole.TEACHER) {
            if (!clazz.getTeacher().getId().equals(user.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not own this class");
            }
            return clazz;
        }
        if (!enrollmentRepository.existsByClazzIdAndStudentId(classId, user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not enrolled in this class");
        }
        return clazz;
    }

    public ClassEntity requireTeacherOwnsClass(UUID classId, UserEntity user) {
        if (user.getRole() != UserRole.TEACHER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only teachers can perform this action");
        }
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CLASS_NOT_FOUND", "Class not found"));
        if (!clazz.getTeacher().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not own this class");
        }
        return clazz;
    }

    public AssignmentEntity requireAssignmentAccess(UUID assignmentId, UserEntity user) {
        AssignmentEntity assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND", "Assignment not found"));
        requireClassAccess(assignment.getClazz().getId(), user);
        if (user.getRole() == UserRole.STUDENT && !assignment.isPublished()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ASSIGNMENT_UNPUBLISHED", "Assignment is not published yet");
        }
        return assignment;
    }

    public AssignmentEntity requireTeacherOwnsAssignment(UUID assignmentId, UserEntity user) {
        AssignmentEntity assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND", "Assignment not found"));
        requireTeacherOwnsClass(assignment.getClazz().getId(), user);
        return assignment;
    }

    public QuestionEntity requireQuestionAccess(UUID questionId, UserEntity user) {
        QuestionEntity question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUESTION_NOT_FOUND", "Question not found"));
        requireAssignmentAccess(question.getAssignment().getId(), user);
        return question;
    }

    public QuestionEntity requireTeacherOwnsQuestion(UUID questionId, UserEntity user) {
        QuestionEntity question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUESTION_NOT_FOUND", "Question not found"));
        requireTeacherOwnsAssignment(question.getAssignment().getId(), user);
        return question;
    }

    public SubmissionEntity requireSubmissionAccess(UUID submissionId, UserEntity user) {
        SubmissionEntity submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SUBMISSION_NOT_FOUND", "Submission not found"));
        if (user.getRole() == UserRole.TEACHER) {
            requireTeacherOwnsClass(submission.getAssignment().getClazz().getId(), user);
            return submission;
        }
        if (!submission.getStudent().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You can only access your own submissions");
        }
        return submission;
    }

    public SubmissionEntity requireTeacherOwnsSubmission(UUID submissionId, UserEntity user) {
        SubmissionEntity submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SUBMISSION_NOT_FOUND", "Submission not found"));
        requireTeacherOwnsClass(submission.getAssignment().getClazz().getId(), user);
        return submission;
    }
}
