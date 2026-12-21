package com.oralai.academic.domain;

import java.util.UUID;

public class QuestionNotFoundException extends RuntimeException {
    public QuestionNotFoundException(UUID id) {
        super("Question " + id + " was not found");
    }
}
