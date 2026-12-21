package com.oralai.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.oralai.identity.domain.model.UserAccount;
import com.oralai.identity.domain.repository.UserRepository;
import com.oralai.identity.infrastructure.security.ServiceClientsProperties;
import com.oralai.identity.infrastructure.security.AuthAttemptProperties;
import com.oralai.identity.infrastructure.security.SecurityAuditLogger;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UserRepository users;

    @Mock
    private PasswordService passwords;

    @Mock
    private TokenService tokens;

    @Mock
    private RefreshTokenService refreshTokens;

    @Mock
    private SecurityAuditLogger audit;

    private AuthService auth;

    @BeforeEach
    void setUp() {
        lenient().when(passwords.isSupportedLength(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        auth = new AuthService(
                users,
                passwords,
                tokens,
                refreshTokens,
                new ServiceClientsProperties(Map.of(
                        "academic-service",
                        new ServiceClientsProperties.ServiceClient(
                                "secret-value", "academic-service", Set.of("QUESTION_READ")))),
                new AuthAttemptProperties(5, Duration.ofMinutes(15)),
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC),
                audit);
    }

    @Test
    void invalidCredentialsUseGenericFailureAndDummyPasswordCheck() {
        when(users.findByEmail("person@example.com")).thenReturn(Optional.empty());

        assertThrows(
                IdentityExceptions.InvalidCredentials.class,
                () -> auth.login("person@example.com", "wrong-password"));

        verify(passwords).performDummyVerification("wrong-password");
        verify(tokens, never()).issueUserToken(any());
    }

    @Test
    void disabledUserCannotObtainTokens() {
        UserAccount disabled = user(false);
        when(users.findByEmail(disabled.email())).thenReturn(Optional.of(disabled));
        when(passwords.matches("correct-password", disabled.passwordHash())).thenReturn(true);

        assertThrows(
                IdentityExceptions.InvalidCredentials.class,
                () -> auth.login(disabled.email(), "correct-password"));

        verify(tokens, never()).issueUserToken(any());
        verify(refreshTokens, never()).issueFor(any());
    }

    @Test
    void serviceTokenUsesOnlyConfiguredAudienceAndPermissions() {
        when(tokens.issueServiceToken(
                        "academic-service", "academic-service", Set.of("QUESTION_READ")))
                .thenReturn(new IssuedAccessToken("signed-jwt", 600));

        IssuedAccessToken issued = auth.issueServiceToken("academic-service", "secret-value");

        assertEquals("signed-jwt", issued.value());
        verify(tokens).issueServiceToken(
                "academic-service", "academic-service", Set.of("QUESTION_READ"));
    }

    @Test
    void invalidServiceSecretDoesNotIssueToken() {
        assertThrows(
                IdentityExceptions.InvalidCredentials.class,
                () -> auth.issueServiceToken("academic-service", "wrong-secret"));

        verify(tokens, never()).issueServiceToken(any(), any(), any());
    }

    private static UserAccount user(boolean active) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new UserAccount(
                UUID.randomUUID(),
                "Test User",
                "person@example.com",
                "password-hash",
                active,
                now,
                now,
                Set.of("CANDIDATE"),
                Set.of("EXAM_READ"));
    }
}
