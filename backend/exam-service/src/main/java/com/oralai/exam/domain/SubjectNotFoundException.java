package com.oralai.exam.domain;

import java.util.UUID;

public class SubjectNotFoundException extends RuntimeException {
    public SubjectNotFoundException(UUID id) {
        super("Subject " + id + " was not found in Academic Service");
    }
}
