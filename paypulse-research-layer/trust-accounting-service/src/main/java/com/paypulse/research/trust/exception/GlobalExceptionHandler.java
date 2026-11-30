package com.paypulse.research.trust.exception;

import com.paypulse.research.trust.config.CorrelationIdFilter;
import com.paypulse.research.trust.model.dto.ErrorResponseDto;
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

    @ExceptionHandler(NullifierAlreadySpentException.class)
    public ResponseEntity<ErrorResponseDto> handleNullifierAlreadySpent(NullifierAlreadySpentException ex) {
        log.warn("[DOUBLE_SPEND_ATTACK_PREVENTED] Nullifier: {}, Correlation: {}", ex.getNullifierHash(), getCorrelationId());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                ErrorResponseDto.builder()
                        .errorCode("NULLIFIER_ALREADY_SPENT")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .details(List.of("Nullifier hash: " + ex.getNullifierHash()))
                        .build()
        );
    }

    @ExceptionHandler(InvalidSpendingAuthorityException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidSpendingAuthority(InvalidSpendingAuthorityException ex) {
        log.warn("[SPENDING_AUTH_REJECTED] Reason: {}, Correlation: {}", ex.getMessage(), getCorrelationId());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                ErrorResponseDto.builder()
                        .errorCode("INVALID_SPENDING_AUTHORITY")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }

    @ExceptionHandler(SpendingLimitExceededException.class)
    public ResponseEntity<ErrorResponseDto> handleSpendingLimitExceeded(SpendingLimitExceededException ex) {
        log.warn("[SPENDING_LIMIT_BREACH] Reason: {}, Correlation: {}", ex.getMessage(), getCorrelationId());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                ErrorResponseDto.builder()
                        .errorCode("SPENDING_LIMIT_EXCEEDED")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }

    @ExceptionHandler(InvalidBalanceBandException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidBalanceBand(InvalidBalanceBandException ex) {
        log.warn("[BALANCE_BAND_BREACH] Reason: {}, Correlation: {}", ex.getMessage(), getCorrelationId());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                ErrorResponseDto.builder()
                        .errorCode("INVALID_BALANCE_BAND")
                        .message(ex.getMessage())
                        .correlationId(getCorrelationId())
                        .timestamp(Instant.now())
                        .build()
        );
    }

    @ExceptionHandler(PropertyNotFoundException.class)
    public ResponseEntity<ErrorResponseDto> handlePropertyNotFound(PropertyNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                ErrorResponseDto.builder()
                        .errorCode("PROPERTY_NOT_FOUND")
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
