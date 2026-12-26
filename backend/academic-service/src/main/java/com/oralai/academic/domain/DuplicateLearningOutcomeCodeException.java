package com.oralai.academic.domain;

public class DuplicateLearningOutcomeCodeException extends RuntimeException {
    public DuplicateLearningOutcomeCodeException(String code) {
        super("Learning outcome code already exists in this subject: " + code);
    }
}
