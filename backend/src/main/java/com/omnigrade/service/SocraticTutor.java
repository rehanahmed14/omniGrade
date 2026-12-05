package com.omnigrade.service;

import com.omnigrade.domain.PracticeAttemptEntity;
import com.omnigrade.domain.QuestionEntity;
import com.omnigrade.domain.RubricCriterionEntity;
import java.util.List;

public interface SocraticTutor {

    record SocraticFeedback(
            String socraticHint,
            List<String> misconceptions,
            String readinessLevel) {}

    SocraticFeedback guide(
            QuestionEntity question,
            List<RubricCriterionEntity> criteria,
            List<PracticeAttemptEntity> priorAttempts,
            String studentAnswerText);
}
