package com.paypulse.research.tla.model.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorResponseDto {
    private String errorCode;
    private String message;
    private Long timestampEpochMs;
    private String correlationId;
}
