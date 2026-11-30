package com.paypulse.research.rollback.exception;

import com.paypulse.research.rollback.config.CorrelationIdFilter;
import com.paypulse.research.rollback.model.dto.ErrorResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private String getCorrelationId() {
        String cid = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        return cid != null ? cid : "N/A";
    }

    @ExceptionHandler(InvalidAttestationSignatureException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidSignature(InvalidAttestationSignatureException ex) {
        log.warn("[ATTESTATION_SIG_REJECTED] Reason: {}, Correlation: {}", ex.getMessage(), getCorrelationId());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                ErrorResponseDto.builder()
                        .errorCode("INVALID_ATTESTATION_SIGNATURE")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }

    @ExceptionHandler(TemporalBoundaryBreachException.class)
    public ResponseEntity<ErrorResponseDto> handleTemporalBreach(TemporalBoundaryBreachException ex) {
        log.warn("[TEMPORAL_BOUNDARY_BREACH] Reason: {}, Correlation: {}", ex.getMessage(), getCorrelationId());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                ErrorResponseDto.builder()
                        .errorCode("TEMPORAL_BOUNDARY_BREACH")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }

    @ExceptionHandler(PolicyNotFoundException.class)
    public ResponseEntity<ErrorResponseDto> handlePolicyNotFound(PolicyNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                ErrorResponseDto.builder()
                        .errorCode("POLICY_NOT_FOUND")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDto> handleValidationErrors(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                ErrorResponseDto.builder()
                        .errorCode("VALIDATION_FAILED")
                        .message("Request validation failed")
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .details(errors)
                        .build()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDto> handleGenericException(Exception ex) {
        log.error("[SYSTEM_ERROR] Unexpected internal error, Correlation: {}", getCorrelationId(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                ErrorResponseDto.builder()
                        .errorCode("INTERNAL_SERVER_ERROR")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }
}
