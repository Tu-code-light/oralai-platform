package com.oralai.identity.application;

public final class IdentityExceptions {
    private IdentityExceptions() {
    }

    public static class InvalidCredentials extends RuntimeException {
        public InvalidCredentials() {
            super("Invalid credentials");
        }
    }

    public static class DuplicateEmail extends RuntimeException {
        public DuplicateEmail() {
            super("Email is already registered");
        }
    }

    public static class NotFound extends RuntimeException {
        public NotFound(String resource) {
            super(resource + " not found");
        }
    }

    public static class InvalidRequest extends RuntimeException {
        public InvalidRequest(String message) {
            super(message);
        }
    }
}
