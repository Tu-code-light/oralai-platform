package com.oralai.identity.application;

import java.util.UUID;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PasswordService {
    private final PasswordEncoder passwordEncoder;
    private final String dummyPasswordHash;

    public PasswordService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public String hash(String rawPassword) {
        if (!isSupportedLength(rawPassword)) {
            throw new IdentityExceptions.InvalidRequest("Password exceeds BCrypt's 72-byte input limit");
        }
        return passwordEncoder.encode(rawPassword);
    }

    public boolean matches(String rawPassword, String passwordHash) {
        return isSupportedLength(rawPassword) && passwordEncoder.matches(rawPassword, passwordHash);
    }

    public void performDummyVerification(String rawPassword) {
        passwordEncoder.matches(rawPassword, dummyPasswordHash);
    }

    public boolean isSupportedLength(String rawPassword) {
        return rawPassword != null
                && rawPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
