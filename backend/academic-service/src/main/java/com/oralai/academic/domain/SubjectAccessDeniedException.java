package com.oralai.academic.domain;

public class SubjectAccessDeniedException extends RuntimeException {
    public SubjectAccessDeniedException() {
        super("The caller is not allowed to perform this operation");
    }
}
