package com.oralai.exam.domain;

public class ExamAccessDeniedException extends RuntimeException {
    public ExamAccessDeniedException() {
        super("The caller is not allowed to perform this operation");
    }
}
