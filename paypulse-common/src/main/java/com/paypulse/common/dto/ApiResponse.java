package com.paypulse.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.time.Instant;

/**
 * Standardized API response wrapper for all PayPulse REST services.
 *
 * @param <T> Payload body type
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        int statusCode,
        String message,
        T data,
        Instant timestamp,
        String traceId
) implements Serializable {

    public static <T> ApiResponse<T> success(T data, String message) {
        return new ApiResponse<>(true, 200, message, data, Instant.now(), null);
    }

    public static <T> ApiResponse<T> success(T data) {
        return success(data, "Operation completed successfully");
    }

    public static <T> ApiResponse<T> created(T data, String message) {
        return new ApiResponse<>(true, 201, message, data, Instant.now(), null);
    }

    public static <T> ApiResponse<T> error(int statusCode, String message, String traceId) {
        return new ApiResponse<>(false, statusCode, message, null, Instant.now(), traceId);
    }
}
