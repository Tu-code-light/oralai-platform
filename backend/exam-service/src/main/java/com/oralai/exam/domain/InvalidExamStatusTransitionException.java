package com.oralai.exam.domain;

public class InvalidExamStatusTransitionException extends RuntimeException {
    public InvalidExamStatusTransitionException(ExamStatus current, ExamStatus next) {
        super("Exam session status cannot transition from " + current + " to " + next);
    }
}
