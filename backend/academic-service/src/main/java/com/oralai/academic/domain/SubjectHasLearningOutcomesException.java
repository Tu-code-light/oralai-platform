package com.oralai.academic.domain;

import java.util.UUID;

public class SubjectHasLearningOutcomesException extends RuntimeException {
    public SubjectHasLearningOutcomesException(UUID subjectId) {
        super("Subject " + subjectId + " is referenced by one or more learning outcomes");
    }
}
