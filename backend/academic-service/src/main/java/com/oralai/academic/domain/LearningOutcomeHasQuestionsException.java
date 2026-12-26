package com.oralai.academic.domain;

import java.util.UUID;

public class LearningOutcomeHasQuestionsException extends RuntimeException {
    public LearningOutcomeHasQuestionsException(UUID id) {
        super("Learning outcome " + id + " is referenced by one or more questions");
    }
}
