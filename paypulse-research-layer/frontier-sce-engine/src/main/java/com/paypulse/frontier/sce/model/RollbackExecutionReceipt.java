package com.paypulse.frontier.sce.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RollbackExecutionReceipt {
    private String gtxId;
    private long rollbackTimestamp;
    private String failureCause;
    private List<Integer> compensatedLegIndices;
    private String stateVectorHashBefore;
    private String stateVectorHashAfter;
    private String compensationSignature;
    private boolean atomicRollbackSuccess;
    private String auditMessage;
}
