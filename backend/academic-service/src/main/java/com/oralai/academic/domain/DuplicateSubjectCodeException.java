package com.oralai.academic.domain;

public class DuplicateSubjectCodeException extends RuntimeException {
    public DuplicateSubjectCodeException(String code) {
        super("Subject code already exists: " + code);
    }
}
