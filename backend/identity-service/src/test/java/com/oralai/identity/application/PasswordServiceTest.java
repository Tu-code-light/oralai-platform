package com.oralai.identity.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PasswordServiceTest {
    private final PasswordService passwords =
            new PasswordService(new BCryptPasswordEncoder(4));

    @Test
    void hashesPasswordsAndRejectsUnsupportedBcryptInputLength() {
        String hash = passwords.hash("a-secure-password");

        assertTrue(passwords.matches("a-secure-password", hash));
        assertFalse(passwords.matches("different-password", hash));
        assertFalse(passwords.isSupportedLength("é".repeat(37)));
        assertThrows(
                IdentityExceptions.InvalidRequest.class,
                () -> passwords.hash("é".repeat(37)));
    }
}
