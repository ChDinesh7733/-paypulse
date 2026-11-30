package com.paypulse.research.tla.exception;

import com.paypulse.research.tla.model.dto.ErrorResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(PaymentNotFoundException.class)
    public ResponseEntity<ErrorResponseDto> handleNotFound(PaymentNotFoundException e) {
        log.warn("[PAYMENT_NOT_FOUND] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                ErrorResponseDto.builder()
                        .errorCode("PAYMENT_NOT_FOUND")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(TlaInvariantViolationException.class)
    public ResponseEntity<ErrorResponseDto> handleInvariantViolation(TlaInvariantViolationException e) {
        log.error("[TLA_INVARIANT_VIOLATION] Invariant: {}, Message: {}", e.getInvariantName(), e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                ErrorResponseDto.builder()
                        .errorCode(e.getInvariantName())
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(InvalidStateTransitionException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidTransition(InvalidStateTransitionException e) {
        log.warn("[INVALID_STATE_TRANSITION] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                ErrorResponseDto.builder()
                        .errorCode("INVALID_STATE_TRANSITION")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ErrorResponseDto> handleBadRequest(RuntimeException e) {
        log.warn("[BAD_REQUEST] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                ErrorResponseDto.builder()
                        .errorCode("BAD_REQUEST")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDto> handleGeneric(Exception e) {
        log.error("[INTERNAL_SERVER_ERROR] Unexpected error: {}", e.getMessage(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                ErrorResponseDto.builder()
                        .errorCode("INTERNAL_ERROR")
                        .message("Internal server error: " + e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }
}
