package com.omnigrade.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.AssignmentEntity;
import com.omnigrade.domain.ClassEnrollmentEntity;
import com.omnigrade.domain.ClassEntity;
import com.omnigrade.domain.DefenseMessageEntity;
import com.omnigrade.domain.DefenseStatus;
import com.omnigrade.domain.DefenseThreadEntity;
import com.omnigrade.domain.EvaluationCriterionEntity;
import com.omnigrade.domain.EvaluationEntity;
import com.omnigrade.domain.EvaluationJobEntity;
import com.omnigrade.domain.EvaluationJobStatus;
import com.omnigrade.domain.PracticeAttemptEntity;
import com.omnigrade.domain.PracticeSessionEntity;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.QuestionType;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.RubricVersionEntity;
import com.omnigrade.domain.SubmissionEntity;
import com.omnigrade.domain.SubmissionFileEntity;
import com.omnigrade.domain.SubmissionStatus;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.repository.AssignmentRepository;
import com.omnigrade.repository.ClassEnrollmentRepository;
import com.omnigrade.repository.ClassRepository;
import com.omnigrade.repository.DefenseMessageRepository;
import com.omnigrade.repository.DefenseThreadRepository;
import com.omnigrade.repository.EvaluationCriterionRepository;
import com.omnigrade.repository.EvaluationJobRepository;
import com.omnigrade.repository.EvaluationRepository;
import com.omnigrade.repository.PracticeAttemptRepository;
import com.omnigrade.repository.PracticeSessionRepository;
import com.omnigrade.repository.QuestionRepository;
import com.omnigrade.repository.RubricCriterionRepository;
import com.omnigrade.repository.RubricVersionRepository;
import com.omnigrade.repository.SubmissionFileRepository;
import com.omnigrade.repository.SubmissionRepository;
import com.omnigrade.repository.UserRepository;
import com.omnigrade.service.AuditService;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"dev", "prod"})
public class DevDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ClassRepository classRepository;
    private final ClassEnrollmentRepository enrollmentRepository;
    private final AssignmentRepository assignmentRepository;
    private final QuestionRepository questionRepository;
    private final RubricVersionRepository rubricVersionRepository;
    private final RubricCriterionRepository rubricCriterionRepository;
    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository fileRepository;
    private final EvaluationJobRepository jobRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationCriterionRepository evaluationCriterionRepository;
    private final DefenseThreadRepository defenseThreadRepository;
    private final DefenseMessageRepository defenseMessageRepository;
    private final PracticeSessionRepository practiceSessionRepository;
    private final PracticeAttemptRepository practiceAttemptRepository;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;
    private final String localStoragePath;

    public DevDataSeeder(
            UserRepository userRepository,
            ClassRepository classRepository,
            ClassEnrollmentRepository enrollmentRepository,
            AssignmentRepository assignmentRepository,
            QuestionRepository questionRepository,
            RubricVersionRepository rubricVersionRepository,
            RubricCriterionRepository rubricCriterionRepository,
            SubmissionRepository submissionRepository,
            SubmissionFileRepository fileRepository,
            EvaluationJobRepository jobRepository,
            EvaluationRepository evaluationRepository,
            EvaluationCriterionRepository evaluationCriterionRepository,
            DefenseThreadRepository defenseThreadRepository,
            DefenseMessageRepository defenseMessageRepository,
            PracticeSessionRepository practiceSessionRepository,
            PracticeAttemptRepository practiceAttemptRepository,
            AuditService auditService,
            PasswordEncoder passwordEncoder,
            ObjectMapper objectMapper,
            @Value("${omnigrade.storage.local-path}") String localStoragePath) {
        this.userRepository = userRepository;
        this.classRepository = classRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.questionRepository = questionRepository;
        this.rubricVersionRepository = rubricVersionRepository;
        this.rubricCriterionRepository = rubricCriterionRepository;
        this.submissionRepository = submissionRepository;
        this.fileRepository = fileRepository;
        this.jobRepository = jobRepository;
        this.evaluationRepository = evaluationRepository;
        this.evaluationCriterionRepository = evaluationCriterionRepository;
        this.defenseThreadRepository = defenseThreadRepository;
        this.defenseMessageRepository = defenseMessageRepository;
        this.practiceSessionRepository = practiceSessionRepository;
        this.practiceAttemptRepository = practiceAttemptRepository;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
        this.localStoragePath = localStoragePath;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        Instant now = Instant.now();

        UserEntity teacher = userRepository.findByEmailIgnoreCase("teacher@omnigrade.edu")
                .orElseGet(() -> userRepository.save(new UserEntity(
                        UUID.randomUUID(),
                        "teacher@omnigrade.edu",
                        passwordEncoder.encode("Password123!"),
                        "Dr. Ada Lovelace",
                        UserRole.TEACHER,
                        now)));

        UserEntity student = userRepository.findByEmailIgnoreCase("student@omnigrade.edu")
                .orElseGet(() -> userRepository.save(new UserEntity(
                        UUID.randomUUID(),
                        "student@omnigrade.edu",
                        passwordEncoder.encode("Password123!"),
                        "Alan Turing",
                        UserRole.STUDENT,
                        now)));

        if (classRepository.findByJoinCodeIgnoreCase("CS201A").isPresent()) {
            return;
        }

        // Classes
        ClassEntity cs201 = classRepository.save(new ClassEntity(
                UUID.randomUUID(), teacher, "Data Structures & Algorithms", "CS201", "CS201A", now));
        ClassEntity cs304 = classRepository.save(new ClassEntity(
                UUID.randomUUID(), teacher, "Database Management Systems", "CS304", "DB304B", now));

        enrollmentRepository.save(new ClassEnrollmentEntity(UUID.randomUUID(), cs201, student, now));
        enrollmentRepository.save(new ClassEnrollmentEntity(UUID.randomUUID(), cs304, student, now));

        // Assignments
        AssignmentEntity avlAssign = assignmentRepository.save(new AssignmentEntity(
                UUID.randomUUID(),
                cs201,
                "Lab 1: AVL & Binary Search Trees",
                "Draw balanced AVL trees after insertions and label balance factors.",
                now.plus(7, ChronoUnit.DAYS),
                true,
                now));

        AssignmentEntity erAssign = assignmentRepository.save(new AssignmentEntity(
                UUID.randomUUID(),
                cs304,
                "Assignment 2: University ER Schema",
                "Design an ER diagram with entities, keys, and cardinalities.",
                now.plus(10, ChronoUnit.DAYS),
                true,
                now));

        // Questions & Versioned Rubrics
        QuestionEntity avlQ = questionRepository.save(new QuestionEntity(
                UUID.randomUUID(),
                avlAssign,
                1,
                "AVL Tree Insertion & Balance Factors",
                "Insert keys 10, 20, 30, 15, 25 into an initially empty AVL tree. Show the final balanced tree and label balance factors at each node.",
                QuestionType.DIAGRAM,
                new BigDecimal("10.00"),
                now));

        RubricVersionEntity avlV1 = rubricVersionRepository.save(new RubricVersionEntity(
                UUID.randomUUID(), avlQ, 1, false, "Initial draft rubric", now.minus(1, ChronoUnit.HOURS)));
        rubricCriterionRepository.saveAll(List.of(
                new RubricCriterionEntity(UUID.randomUUID(), avlV1, 1, "c1", "Rotations", "Correct single/double rotations", new BigDecimal("5.00"), null),
                new RubricCriterionEntity(UUID.randomUUID(), avlV1, 2, "c2", "Balance Factors", "All balance factors labeled", new BigDecimal("5.00"), null)));

        RubricVersionEntity avlV2 = rubricVersionRepository.save(new RubricVersionEntity(
                UUID.randomUUID(), avlQ, 2, true, "Split final structure weight", now));
        rubricCriterionRepository.saveAll(List.of(
                new RubricCriterionEntity(UUID.randomUUID(), avlV2, 1, "c1", "Rotation Identification", "Correct left/right rotation steps", new BigDecimal("4.00"), null),
                new RubricCriterionEntity(UUID.randomUUID(), avlV2, 2, "c2", "Balance Factors", "Accurate BF at every node", new BigDecimal("4.00"), null),
                new RubricCriterionEntity(UUID.randomUUID(), avlV2, 3, "c3", "Final Tree Structure", "Balanced BST ordering preserved", new BigDecimal("2.00"), null)));

        QuestionEntity bstQ = questionRepository.save(new QuestionEntity(
                UUID.randomUUID(),
                avlAssign,
                2,
                "BST In-Order Traversal",
                "Explain why in-order traversal of a Binary Search Tree yields sorted keys and state its time complexity.",
                QuestionType.WRITTEN,
                new BigDecimal("5.00"),
                now));
        RubricVersionEntity bstV1 = rubricVersionRepository.save(new RubricVersionEntity(
                UUID.randomUUID(), bstQ, 1, true, "Standard rubric", now));
        rubricCriterionRepository.saveAll(List.of(
                new RubricCriterionEntity(UUID.randomUUID(), bstV1, 1, "c1", "Traversal Logic", "Left-Root-Right explanation", new BigDecimal("3.00"), null),
                new RubricCriterionEntity(UUID.randomUUID(), bstV1, 2, "c2", "Time Complexity", "O(n) time and O(h) space", new BigDecimal("2.00"), null)));

        QuestionEntity erQ = questionRepository.save(new QuestionEntity(
                UUID.randomUUID(),
                erAssign,
                1,
                "University ER Diagram",
                "Draw an ER diagram for Students, Courses, and Enrollments with primary keys and many-to-many cardinality.",
                QuestionType.DIAGRAM,
                new BigDecimal("10.00"),
                now));
        RubricVersionEntity erV1 = rubricVersionRepository.save(new RubricVersionEntity(
                UUID.randomUUID(), erQ, 1, true, "ER rubric v1", now));
        rubricCriterionRepository.saveAll(List.of(
                new RubricCriterionEntity(UUID.randomUUID(), erV1, 1, "c1", "Entities & Primary Keys", "Student, Course entities with PKs", new BigDecimal("4.00"), null),
                new RubricCriterionEntity(UUID.randomUUID(), erV1, 2, "c2", "Relationships & Cardinality", "M:N enrollment cardinality", new BigDecimal("4.00"), null),
                new RubricCriterionEntity(UUID.randomUUID(), erV1, 3, "c3", "Attributes", "Relevant descriptive attributes", new BigDecimal("2.00"), null)));

        // Sample Submission with real diagram image
        UUID subId = UUID.randomUUID();
        SubmissionEntity sub = submissionRepository.save(new SubmissionEntity(
                subId, avlAssign, avlQ, student, avlV2, SubmissionStatus.NEEDS_MANUAL_REVIEW,
                "Uploaded handwritten AVL tree solution.", now.minus(20, ChronoUnit.MINUTES)));
        sub.setEvaluatedAt(now.minus(19, ChronoUnit.MINUTES));
        submissionRepository.save(sub);

        Path sampleImg = Path.of("..", "phase0-eval", "gold_set", "ds_03_avl_missing_bf", "submission.png").toAbsolutePath().normalize();
        if (!Files.exists(sampleImg)) {
            sampleImg = Path.of("phase0-eval", "gold_set", "ds_03_avl_missing_bf", "submission.png").toAbsolutePath().normalize();
        }
        byte[] imgBytes = Files.exists(sampleImg)
                ? Files.readAllBytes(sampleImg)
                : new byte[] {(byte) 137, 80, 78, 71, 13, 10, 26, 10};

        Path storageRoot = Path.of(localStoragePath).toAbsolutePath().normalize();
        Path subDir = storageRoot.resolve(subId.toString());
        Files.createDirectories(subDir);
        Path targetFile = subDir.resolve("avl_submission.png");
        Files.write(targetFile, imgBytes);
        String relPath = storageRoot.relativize(targetFile).toString().replace("\\", "/");

        fileRepository.save(new SubmissionFileEntity(
                UUID.randomUUID(), sub, "avl_submission.png", "image/png", imgBytes.length, relPath, now));

        EvaluationJobEntity job = new EvaluationJobEntity(
                UUID.randomUUID(), sub, EvaluationJobStatus.COMPLETED, 1, now.minus(20, ChronoUnit.MINUTES), now.minus(19, ChronoUnit.MINUTES));
        jobRepository.save(job);

        EvaluationEntity eval = evaluationRepository.save(new EvaluationEntity(
                UUID.randomUUID(),
                sub,
                avlV2,
                "gemini",
                "gemini-3.5-flash-lite",
                "phase2-v1",
                new BigDecimal("8.00"),
                new BigDecimal("8.00"),
                new BigDecimal("10.00"),
                new BigDecimal("0.680"),
                true,
                "Balance factor labels near right subtree are faint; teacher verification recommended.",
                "AVL tree with root 20, left child 10 (15), right child 30 (25). Rotation sequence is valid; two balance factors are missing.",
                now.minus(19, ChronoUnit.MINUTES)));

        evaluationCriterionRepository.saveAll(List.of(
                new EvaluationCriterionEntity(
                        UUID.randomUUID(), eval, 1, "c1", "Rotation Identification",
                        new BigDecimal("4.00"), new BigDecimal("4.00"), new BigDecimal("4.00"),
                        new BigDecimal("0.920"), "Correct left rotation performed on 10-20-30.",
                        objectMapper.writeValueAsString(List.of("Root promoted to 20"))),
                new EvaluationCriterionEntity(
                        UUID.randomUUID(), eval, 2, "c2", "Balance Factors",
                        new BigDecimal("4.00"), new BigDecimal("2.00"), new BigDecimal("2.00"),
                        new BigDecimal("0.640"), "Balance factors for nodes 25 and 30 are missing or faint.",
                        objectMapper.writeValueAsString(List.of("Right subtree BF labels omitted"))),
                new EvaluationCriterionEntity(
                        UUID.randomUUID(), eval, 3, "c3", "Final Tree Structure",
                        new BigDecimal("2.00"), new BigDecimal("2.00"), new BigDecimal("2.00"),
                        new BigDecimal("0.950"), "Final BST ordering and height balance are valid.",
                        objectMapper.writeValueAsString(List.of("Height-balanced tree")))));

        auditService.record(sub, null, "AI_SYSTEM", "AI_EVALUATED", null, new BigDecimal("8.00"),
                "Initial Gemini evaluation (needsManualReview=true)");

        // Defense thread
        DefenseThreadEntity thread = defenseThreadRepository.save(new DefenseThreadEntity(
                UUID.randomUUID(), sub, student, DefenseStatus.OPEN, 1,
                now.plus(7, ChronoUnit.DAYS), now.minus(10, ChronoUnit.MINUTES)));
        defenseMessageRepository.save(new DefenseMessageEntity(
                UUID.randomUUID(), thread, student, "STUDENT", "c2",
                "I wrote BF=0 beside node 25 and BF=1 beside node 30 in light pencil on the right margin.",
                now.minus(10, ChronoUnit.MINUTES)));
        auditService.record(sub, student, "STUDENT", "DEFENSE_OPENED", new BigDecimal("8.00"), new BigDecimal("8.00"),
                "Student challenged criterion c2");

        // Practice Lab session
        PracticeSessionEntity session = practiceSessionRepository.save(new PracticeSessionEntity(
                UUID.randomUUID(), avlQ, student, "ACTIVE", 1, now.minus(30, ChronoUnit.MINUTES), now.minus(25, ChronoUnit.MINUTES)));
        practiceAttemptRepository.save(new PracticeAttemptEntity(
                UUID.randomUUID(),
                session,
                1,
                "After inserting 10, 20, 30, I rotated node 30 to become the root.",
                "Rotation is needed, but check which node is in the middle of the 10-20-30 imbalance. Which node becomes the new root after a single left rotation?",
                objectMapper.writeValueAsString(List.of("Root selection during left rotation")),
                "GETTING_CLOSE",
                now.minus(25, ChronoUnit.MINUTES)));
    }
}
