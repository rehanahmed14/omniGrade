package com.omnigrade.service;

import com.omnigrade.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;

public interface QuestionPaperExtractor {

    record ExtractedCriterion(
            String criterionCode,
            String title,
            String description,
            BigDecimal maxMarks) {}

    record ExtractedQuestion(
            String title,
            String promptText,
            QuestionType questionType,
            BigDecimal maxMarks,
            List<ExtractedCriterion> criteria) {}

    List<ExtractedQuestion> extractFromPaper(byte[] fileBytes, String contentType);
}
