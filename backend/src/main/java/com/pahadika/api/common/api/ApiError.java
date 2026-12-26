package com.pahadika.api.common.api;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String code,
        String message,
        String path,
        List<FieldViolation> fieldErrors) {

    public ApiError {
        fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    public static ApiError of(int status, String code, String message, String path) {
        return new ApiError(
                OffsetDateTime.now(ZoneOffset.UTC),
                status,
                code,
                message,
                path,
                List.of());
    }

    public static ApiError validation(String path, List<FieldViolation> fieldErrors) {
        return new ApiError(
                OffsetDateTime.now(ZoneOffset.UTC),
                400,
                "VALIDATION_FAILED",
                "One or more request values are invalid.",
                path,
                fieldErrors);
    }
}

