package com.paypulse.research.batch.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyPaymentInclusionResponse {

    private boolean validInclusion;
    private boolean validPqSignature;
    private boolean overallSettlementValid;
    private String paymentId;
    private String computedLeafHash;
    private String merkleRootHex;
    private String message;
}
