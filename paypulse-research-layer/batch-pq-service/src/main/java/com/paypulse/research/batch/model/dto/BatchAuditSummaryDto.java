package com.paypulse.research.batch.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchAuditSummaryDto {

    private long totalBatches;
    private long totalSettledPayments;
    private BigDecimal totalVolumeSettledUsd;

    // Cryptographic Overhead Comparison
    private long classicalBytesIfSignedIndividually; // N * 3293 bytes
    private long actualPqBytesDispatched;            // TotalBatches * 3293 bytes
    private double overallBandwidthReductionPercentage;

    private List<BatchDetailsResponse> recentBatches;
}
