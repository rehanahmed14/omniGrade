package com.omnigrade.service;

import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricCriterionEntity;
import com.omnigrade.domain.SubmissionFileEntity;
import java.math.BigDecimal;
import java.util.List;

public interface VisionEvaluator {

    record CriterionScore(
            String criterionCode,
            BigDecimal awardedMarks,
            BigDecimal confidence,
            String feedback,
            List<String> evidence) {}

    record EvaluationOutput(
            String provider,
            String model,
            String promptVersion,
            String imageQuality,
            String visualSummary,
            BigDecimal overallConfidence,
            boolean needsManualReview,
            String manualReviewReason,
            List<CriterionScore> criteria) {}

    EvaluationOutput evaluate(
            QuestionEntity question,
            List<RubricCriterionEntity> rubricCriteria,
            List<SubmissionFileEntity> files);
}
