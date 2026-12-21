package com.oralai.academic.domain;

import java.util.UUID;

public class SubjectHasQuestionsException extends RuntimeException {
    public SubjectHasQuestionsException(UUID id) {
        super("Subject " + id + " cannot be deleted while questions reference it");
    }
}
