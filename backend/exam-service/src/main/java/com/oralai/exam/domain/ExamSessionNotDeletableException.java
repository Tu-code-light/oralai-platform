package com.oralai.exam.domain;

import java.util.UUID;

public class ExamSessionNotDeletableException extends RuntimeException {
    public ExamSessionNotDeletableException(UUID id) {
        super("Only a DRAFT exam session can be deleted: " + id);
    }
}
