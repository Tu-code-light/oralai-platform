package com.oralai.academic.presentation;

import com.oralai.academic.domain.DuplicateSubjectCodeException;
import com.oralai.academic.domain.QuestionNotFoundException;
import com.oralai.academic.domain.SubjectHasQuestionsException;
import com.oralai.academic.domain.SubjectAccessDeniedException;
import com.oralai.academic.domain.SubjectNotFoundException;
import com.oralai.academic.domain.DuplicateLearningOutcomeCodeException;
import com.oralai.academic.domain.LearningOutcomeHasQuestionsException;
import com.oralai.academic.domain.LearningOutcomeNotFoundException;
import com.oralai.academic.domain.LearningOutcomeSubjectMismatchException;
import com.oralai.academic.domain.SubjectHasLearningOutcomesException;
import com.oralai.academic.domain.SubjectInactiveException;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler({
        SubjectNotFoundException.class,
        QuestionNotFoundException.class,
        LearningOutcomeNotFoundException.class
    })
    ResponseEntity<ApiError> notFound(RuntimeException exception) {
        return error(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", exception.getMessage(), List.of());
    }

    @ExceptionHandler(SubjectAccessDeniedException.class)
    ResponseEntity<ApiError> forbidden(SubjectAccessDeniedException exception) {
        return error(HttpStatus.FORBIDDEN, "FORBIDDEN", exception.getMessage(), List.of());
    }

    @ExceptionHandler(DuplicateSubjectCodeException.class)
    ResponseEntity<ApiError> duplicateCode(DuplicateSubjectCodeException exception) {
        return error(HttpStatus.CONFLICT, "DUPLICATE_SUBJECT_CODE", exception.getMessage(), List.of());
    }

    @ExceptionHandler({
        SubjectHasQuestionsException.class,
        SubjectHasLearningOutcomesException.class,
        LearningOutcomeHasQuestionsException.class
    })
    ResponseEntity<ApiError> dependencyExists(RuntimeException exception) {
        return error(HttpStatus.CONFLICT, "DEPENDENCY_EXISTS", exception.getMessage(), List.of());
    }

    @ExceptionHandler(DuplicateLearningOutcomeCodeException.class)
    ResponseEntity<ApiError> duplicateLearningOutcomeCode(DuplicateLearningOutcomeCodeException exception) {
        return error(
                HttpStatus.CONFLICT, "DUPLICATE_LEARNING_OUTCOME_CODE", exception.getMessage(), List.of());
    }

    @ExceptionHandler(SubjectInactiveException.class)
    ResponseEntity<ApiError> inactiveSubject(SubjectInactiveException exception) {
        return error(HttpStatus.CONFLICT, "SUBJECT_INACTIVE", exception.getMessage(), List.of());
    }

    @ExceptionHandler(LearningOutcomeSubjectMismatchException.class)
    ResponseEntity<ApiError> learningOutcomeSubjectMismatch(LearningOutcomeSubjectMismatchException exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_LEARNING_OUTCOME_SCOPE", exception.getMessage(), List.of());
    }

    @ExceptionHandler({
        MethodArgumentNotValidException.class,
        ConstraintViolationException.class,
        MethodArgumentTypeMismatchException.class,
        HttpMessageNotReadableException.class
    })
    ResponseEntity<ApiError> validation(Exception exception) {
        if (exception instanceof MethodArgumentNotValidException invalid) {
            List<ApiError.FieldError> errors = invalid.getBindingResult().getFieldErrors().stream()
                    .map(field -> new ApiError.FieldError(field.getField(), field.getDefaultMessage()))
                    .toList();
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed", errors);
        }
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Request validation failed", List.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> invalidArgument(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", exception.getMessage(), List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrityConflict(DataIntegrityViolationException exception) {
        return error(HttpStatus.CONFLICT, "CONSTRAINT_VIOLATION", "The request conflicts with stored data", List.of());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiError> concurrentUpdate(ObjectOptimisticLockingFailureException exception) {
        return error(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "The resource was changed by another request", List.of());
    }

    private static ResponseEntity<ApiError> error(
            HttpStatus status, String code, String message, List<ApiError.FieldError> fields) {
        return ResponseEntity.status(status)
                .body(new ApiError(false, message, code, fields, Instant.now()));
    }
}
