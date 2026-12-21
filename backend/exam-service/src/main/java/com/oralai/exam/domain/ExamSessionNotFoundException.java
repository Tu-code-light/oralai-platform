package com.oralai.exam.domain;

import java.util.UUID;

public class ExamSessionNotFoundException extends RuntimeException {
    public ExamSessionNotFoundException(UUID id) {
        super("Exam session " + id + " was not found");
    }
}
