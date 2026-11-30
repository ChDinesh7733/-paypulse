package com.paypulse.research.batch.model.dto;

import com.paypulse.research.batch.model.enums.BatchStatus;
import com.paypulse.research.batch.model.enums.SettlementRail;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchDetailsResponse {

    private String batchId;
    private Long batchSeq;
    private Integer paymentCount;
    private BigDecimal totalVolumeUsd;
    private String merkleRootHex;
    private String pqSignatureHex;
    private String authorityPublicKeyHex;
    private String pqAlgorithm;
    private BatchStatus status;
    private SettlementRail rail;
    private Long createdEpochMs;
    private Long dispatchedEpochMs;
    private String correlationId;

    // Cryptographic Amortization Economics
    private int rawSignatureBytes;             // 3,293 bytes for ML-DSA-65
    private double amortizedBytesPerPayment;   // 3293 / N
    private double bandwidthSavingsPercentage; // (1 - 1/N) * 100%
}
