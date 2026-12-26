package com.oralai.exam.domain;

public class AcademicServiceUnavailableException extends RuntimeException {
    private final boolean timeout;

    public AcademicServiceUnavailableException(String message, boolean timeout, Throwable cause) {
        super(message, cause);
        this.timeout = timeout;
    }

    public boolean isTimeout() {
        return timeout;
    }
}
