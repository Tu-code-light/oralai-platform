package com.oralai.academic.domain;

import java.util.UUID;

public class SubjectInactiveException extends RuntimeException {
    public SubjectInactiveException(UUID subjectId) {
        super("Learning outcomes cannot be created for inactive subject " + subjectId);
    }
}
