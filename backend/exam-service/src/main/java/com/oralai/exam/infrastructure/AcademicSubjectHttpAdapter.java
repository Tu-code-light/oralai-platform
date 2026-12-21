package com.oralai.exam.infrastructure;

import com.oralai.exam.domain.AcademicServiceUnavailableException;
import com.oralai.exam.domain.SubjectCatalog;
import com.oralai.exam.domain.SubjectNotFoundException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;

@Component
class AcademicSubjectHttpAdapter implements SubjectCatalog {
    private final RestClient academicClient;
    private final ServiceTokenProvider tokenProvider;

    AcademicSubjectHttpAdapter(
            @Qualifier("academicRestClient") RestClient academicClient,
            ServiceTokenProvider tokenProvider) {
        this.academicClient = academicClient;
        this.tokenProvider = tokenProvider;
    }

    @Override
    public void requireExists(UUID subjectId) {
        String token = tokenProvider.getAccessToken();
        try {
            academicClient.get()
                    .uri("/api/v1/subjects/{id}", subjectId)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new SubjectNotFoundException(subjectId);
            }
            throw unavailable("Academic Service rejected or failed the subject lookup", exception, false);
        } catch (ResourceAccessException exception) {
            throw unavailable(
                    "Academic Service could not be reached",
                    exception,
                    causedByTimeout(exception));
        } catch (RestClientException exception) {
            throw unavailable("Academic Service subject lookup failed", exception, false);
        }
    }

    private static AcademicServiceUnavailableException unavailable(
            String message, Throwable cause, boolean timeout) {
        return new AcademicServiceUnavailableException(message, timeout, cause);
    }

    private static boolean causedByTimeout(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
