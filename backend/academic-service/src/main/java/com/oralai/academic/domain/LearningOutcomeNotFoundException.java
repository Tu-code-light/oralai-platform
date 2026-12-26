package com.oralai.academic.domain;

import java.util.UUID;

public class LearningOutcomeNotFoundException extends RuntimeException {
    public LearningOutcomeNotFoundException(UUID id) {
        super("Learning outcome " + id + " was not found");
    }
}
