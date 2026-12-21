package com.oralai.exam.domain;

public final class ExamStatusTransitionPolicy {
    private ExamStatusTransitionPolicy() {}

    public static boolean allows(ExamStatus current, ExamStatus next) {
        return switch (current) {
            case DRAFT -> next == ExamStatus.SCHEDULED || next == ExamStatus.CANCELLED;
            case SCHEDULED -> next == ExamStatus.IN_PROGRESS || next == ExamStatus.CANCELLED;
            case IN_PROGRESS -> next == ExamStatus.COMPLETED || next == ExamStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
