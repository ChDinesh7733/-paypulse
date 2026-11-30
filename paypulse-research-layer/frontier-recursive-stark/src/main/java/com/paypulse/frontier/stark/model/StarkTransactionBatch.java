package com.paypulse.frontier.stark.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StarkTransactionBatch {
    private String batchId;
    @Builder.Default
    private List<StarkTransaction> transactions = new ArrayList<>();
    private String idempotencyChainRoot;
    private long createdTimestamp;
}
