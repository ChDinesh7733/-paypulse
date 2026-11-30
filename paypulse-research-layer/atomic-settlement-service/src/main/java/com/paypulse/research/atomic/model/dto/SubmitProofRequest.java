package com.paypulse.research.atomic.model.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitProofRequest {

    @NotBlank(message = "escrowId is required")
    private String escrowId;

    @NotBlank(message = "rawInput is required")
    private String rawInput;

    @NotBlank(message = "salt is required")
    private String salt;

    @NotBlank(message = "output is required")
    private String output;

    @NotBlank(message = "proofHex is required")
    private String proofHex;
}
