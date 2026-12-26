package com.oralai.exam.infrastructure;

import com.oralai.exam.domain.AcademicServiceUnavailableException;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class IdentityServiceTokenProvider implements ServiceTokenProvider {
    private final RestClient identityClient;
    private final String clientId;
    private final String clientSecret;
    private CachedToken cachedToken;

    IdentityServiceTokenProvider(
            @Qualifier("identityRestClient") RestClient identityClient,
            @Value("${oralai.services.client-id:exam-service}") String clientId,
            @Value("${oralai.services.client-secret:}") String clientSecret) {
        this.identityClient = identityClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public synchronized String getAccessToken() {
        if (cachedToken != null && cachedToken.expiresAt().isAfter(Instant.now())) {
            return cachedToken.value();
        }
        if (clientSecret.isBlank()) {
            throw new AcademicServiceUnavailableException(
                    "Exam Service client credentials are not configured", false, null);
        }
        try {
            ServiceTokenResponse response = identityClient.post()
                    .uri("/api/v1/auth/service-token")
                    .headers(headers -> headers.setBasicAuth(clientId, clientSecret))
                    .retrieve()
                    .body(ServiceTokenResponse.class);
            if (response == null || response.accessToken() == null || response.expiresIn() <= 0) {
                throw new AcademicServiceUnavailableException(
                        "Identity Service returned an invalid service token response", false, null);
            }
            long refreshMargin = Math.min(15, Math.max(1, response.expiresIn() / 5));
            cachedToken = new CachedToken(
                    response.accessToken(), Instant.now().plusSeconds(response.expiresIn() - refreshMargin));
            return cachedToken.value();
        } catch (RestClientException exception) {
            throw new AcademicServiceUnavailableException(
                    "Identity Service is unavailable for service authentication", false, exception);
        }
    }

    private record CachedToken(String value, Instant expiresAt) {}

    private record ServiceTokenResponse(String accessToken, String tokenType, long expiresIn) {}
}
