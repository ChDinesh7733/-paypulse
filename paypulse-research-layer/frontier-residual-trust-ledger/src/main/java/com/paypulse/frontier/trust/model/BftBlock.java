package com.paypulse.frontier.trust.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * Immutable block committed to the Residual Trust Ledger upon 2f + 1 quorum consensus.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BftBlock implements Serializable {

    private long height;
    private String blockHash;
    private String prevHash;
    private TransactionProposal proposal;
    private VectorClock vectorClock;
    private Map<NodeId, String> commitSignatures;
    private long round;
    private Instant committedAt;
}
