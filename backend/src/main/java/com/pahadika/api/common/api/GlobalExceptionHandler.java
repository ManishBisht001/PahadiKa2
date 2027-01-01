package com.pahadika.api.common.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return ResponseEntity.status(403).body(ApiError.of(
                403, "FORBIDDEN", "You do not have permission to perform this action.", request.getRequestURI()));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException exception, HttpServletRequest request) {
        return ResponseEntity.status(exception.status()).body(ApiError.of(
                exception.status().value(), exception.code(), exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleInvalidRequest(
            MethodArgumentNotValidException exception,
            HttpServletRequest request) {
        List<FieldViolation> violations = new ArrayList<>(exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), safeMessage(error.getDefaultMessage())))
                .toList());

        exception.getBindingResult().getGlobalErrors().stream()
                .map(error -> new FieldViolation("_global", safeMessage(error.getDefaultMessage())))
                .forEach(violations::add);

        return ResponseEntity.badRequest().body(ApiError.validation(request.getRequestURI(), violations));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException exception,
            HttpServletRequest request) {
        List<FieldViolation> violations = exception.getConstraintViolations().stream()
                .map(violation -> new FieldViolation(
                        violation.getPropertyPath().toString(),
                        safeMessage(violation.getMessage())))
                .toList();

        return ResponseEntity.badRequest().body(ApiError.validation(request.getRequestURI(), violations));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadableMessage(HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiError.of(
                400,
                "MALFORMED_REQUEST",
                "The request body is missing or cannot be read.",
                request.getRequestURI()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleUploadTooLarge(MaxUploadSizeExceededException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(ApiError.of(
                413,
                "UPLOAD_TOO_LARGE",
                "The uploaded file exceeds the configured size limit.",
                request.getRequestURI()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> handleNotFound(
            NoResourceFoundException exception,
            HttpServletRequest request) {
        return ResponseEntity.status(404).body(ApiError.of(
                404,
                "NOT_FOUND",
                "The requested resource was not found.",
                request.getRequestURI()));
    }

    @ExceptionHandler(ErrorResponseException.class)
    ResponseEntity<ApiError> handleFrameworkError(
            ErrorResponseException exception,
            HttpServletRequest request) {
        HttpStatusCode status = exception.getStatusCode();
        String code = status.value() == 404 ? "NOT_FOUND" : "REQUEST_REJECTED";
        String message = status.is5xxServerError()
                ? "The request could not be completed."
                : "The request could not be processed.";

        return ResponseEntity.status(status).body(ApiError.of(
                status.value(), code, message, request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(
            Exception exception,
            HttpServletRequest request) {
        log.error("Unhandled request failure for {}", request.getRequestURI(), exception);
        return ResponseEntity.internalServerError().body(ApiError.of(
                500,
                "INTERNAL_ERROR",
                "An unexpected error occurred.",
                request.getRequestURI()));
    }

    private static String safeMessage(String message) {
        return message == null || message.isBlank() ? "Invalid value." : message;
    }
}

