package com.oralai.academic.domain;

import java.util.UUID;

public class LearningOutcomeSubjectMismatchException extends RuntimeException {
    public LearningOutcomeSubjectMismatchException(UUID outcomeId, UUID subjectId) {
        super("Learning outcome " + outcomeId + " does not belong to subject " + subjectId);
    }
}
