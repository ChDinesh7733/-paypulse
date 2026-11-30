package com.paypulse.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * Structured RFC 7807 problem details response for PayPulse microservices.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String errorCode,
        String message,
        int status,
        String path,
        Instant timestamp,
        Map<String, String> validationErrors
) implements Serializable {

    public static ErrorResponse of(String errorCode, String message, int status, String path) {
        return new ErrorResponse(errorCode, message, status, path, Instant.now(), null);
    }

    public static ErrorResponse of(String errorCode, String message, int status, String path, Map<String, String> validationErrors) {
        return new ErrorResponse(errorCode, message, status, path, Instant.now(), validationErrors);
    }
}
