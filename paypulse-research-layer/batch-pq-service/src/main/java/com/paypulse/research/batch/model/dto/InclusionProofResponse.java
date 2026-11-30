package com.paypulse.research.batch.model.dto;

import com.paypulse.research.batch.crypto.MerkleInclusionProof;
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
public class InclusionProofResponse {

    private String paymentId;
    private String batchId;
    private Integer leafIndex;
    private String leafHash;
    private String debtorAccount;
    private String creditorAccount;
    private BigDecimal amountUsd;
    private SettlementRail rail;

    private String merkleRootHex;
    private MerkleInclusionProof merkleProof;

    private String pqSignatureHex;
    private String authorityPublicKeyHex;
    private String pqAlgorithm;
}
