package com.paypulse.research.rollback.model.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorResponseDto {
    private String errorCode;
    private String message;
    private String correlationId;
    private Instant timestamp;
    private List<String> details;
}
