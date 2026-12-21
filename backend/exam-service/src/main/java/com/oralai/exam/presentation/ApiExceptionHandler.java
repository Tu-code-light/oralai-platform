package com.oralai.exam.presentation;

import com.oralai.exam.domain.AcademicServiceUnavailableException;
import com.oralai.exam.domain.ExamSessionNotDeletableException;
import com.oralai.exam.domain.ExamSessionNotFoundException;
import com.oralai.exam.domain.ExamAccessDeniedException;
import com.oralai.exam.domain.InvalidExamStatusTransitionException;
import com.oralai.exam.domain.SubjectNotFoundException;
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
    @ExceptionHandler(ExamSessionNotFoundException.class)
    ResponseEntity<ApiError> notFound(ExamSessionNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", exception.getMessage(), List.of());
    }

    @ExceptionHandler(ExamAccessDeniedException.class)
    ResponseEntity<ApiError> forbidden(ExamAccessDeniedException exception) {
        return error(HttpStatus.FORBIDDEN, "FORBIDDEN", exception.getMessage(), List.of());
    }

    @ExceptionHandler(SubjectNotFoundException.class)
    ResponseEntity<ApiError> subjectNotFound(SubjectNotFoundException exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_SUBJECT", exception.getMessage(), List.of());
    }

    @ExceptionHandler(AcademicServiceUnavailableException.class)
    ResponseEntity<ApiError> academicUnavailable(AcademicServiceUnavailableException exception) {
        HttpStatus status = exception.isTimeout() ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.SERVICE_UNAVAILABLE;
        String code = exception.isTimeout() ? "ACADEMIC_SERVICE_TIMEOUT" : "ACADEMIC_SERVICE_UNAVAILABLE";
        return error(status, code, "Subject validation is temporarily unavailable", List.of());
    }

    @ExceptionHandler(InvalidExamStatusTransitionException.class)
    ResponseEntity<ApiError> invalidTransition(InvalidExamStatusTransitionException exception) {
        return error(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION", exception.getMessage(), List.of());
    }

    @ExceptionHandler(ExamSessionNotDeletableException.class)
    ResponseEntity<ApiError> notDeletable(ExamSessionNotDeletableException exception) {
        return error(HttpStatus.CONFLICT, "DEPENDENCY_EXISTS", exception.getMessage(), List.of());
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
