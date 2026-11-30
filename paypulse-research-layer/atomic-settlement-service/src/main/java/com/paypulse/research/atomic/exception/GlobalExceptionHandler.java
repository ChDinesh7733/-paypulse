package com.paypulse.research.atomic.exception;

import com.paypulse.research.atomic.model.dto.ErrorResponseDto;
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

    @ExceptionHandler(EscrowNotFoundException.class)
    public ResponseEntity<ErrorResponseDto> handleNotFound(EscrowNotFoundException e) {
        log.warn("[ESCROW_NOT_FOUND] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                ErrorResponseDto.builder()
                        .errorCode("ESCROW_NOT_FOUND")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(EscrowAlreadyReleasedException.class)
    public ResponseEntity<ErrorResponseDto> handleAlreadyReleased(EscrowAlreadyReleasedException e) {
        log.warn("[ESCROW_ALREADY_RELEASED] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                ErrorResponseDto.builder()
                        .errorCode("ESCROW_ALREADY_RELEASED")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(EscrowExpiredException.class)
    public ResponseEntity<ErrorResponseDto> handleExpired(EscrowExpiredException e) {
        log.warn("[ESCROW_EXPIRED] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.GONE).body(
                ErrorResponseDto.builder()
                        .errorCode("ESCROW_EXPIRED")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(InvalidCommitmentException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidCommitment(InvalidCommitmentException e) {
        log.warn("[INVALID_COMMITMENT] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                ErrorResponseDto.builder()
                        .errorCode("INVALID_INPUT_COMMITMENT")
                        .message(e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }

    @ExceptionHandler(InvalidProofException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidProof(InvalidProofException e) {
        log.warn("[INVALID_PROOF] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                ErrorResponseDto.builder()
                        .errorCode("INVALID_GROTH16_PROOF")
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
                        .message("An internal error occurred: " + e.getMessage())
                        .timestampEpochMs(Instant.now().toEpochMilli())
                        .build()
        );
    }
}
