package com.paypulse.frontier.sce.model;

import jakarta.persistence.*;
import lombok.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

@Entity
@Table(name = "cross_rail_state_vectors")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossRailStateVector {

    private static final String HMAC_KEY = "PayPulseFrontierCrossRailStateVectorCanonicalKey2026";

    @Id
    @Column(name = "gtx_id", length = 64, nullable = false, unique = true)
    private String gtxId;

    @Column(name = "sequence_no", nullable = false)
    private long sequenceNumber;

    @Column(name = "hlc_timestamp", nullable = false)
    private long hlcTimestamp; // Hybrid Logical Clock physical ms + logical seq

    @Column(name = "originator_id", length = 128)
    private String originatorId;

    @Column(name = "beneficiary_id", length = 128)
    private String beneficiaryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_rail", nullable = false)
    private RailType sourceRail;

    @Enumerated(EnumType.STRING)
    @Column(name = "destination_rail", nullable = false)
    private RailType destinationRail;

    @Column(name = "source_amount", precision = 24, scale = 4, nullable = false)
    private BigDecimal sourceAmount;

    @Column(name = "source_currency", length = 10, nullable = false)
    private String sourceCurrency;

    @Column(name = "target_amount", precision = 24, scale = 4, nullable = false)
    private BigDecimal targetAmount;

    @Column(name = "target_currency", length = 10, nullable = false)
    private String targetCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CrossRailStatus status;

    @Column(name = "compliance_envelope_id", length = 128)
    private String complianceEnvelopeId;

    @Column(name = "protocol_fee_amount", precision = 18, scale = 4)
    private BigDecimal protocolFeeAmount;

    @Column(name = "state_vector_hash", length = 128, nullable = false)
    private String stateVectorHash;

    @Column(name = "created_at", nullable = false)
    private long createdAt;

    @Column(name = "updated_at", nullable = false)
    private long updatedAt;

    @Transient
    @Builder.Default
    private List<SettlementLeg> legs = new ArrayList<>();

    @Transient
    @Builder.Default
    private List<String> auditTrail = new ArrayList<>();

    /**
     * Updates the cryptographic state vector hash using HMAC-SHA256 chained across mutations.
     */
    public void recordTransition(String action, String details, long timestamp) {
        this.updatedAt = timestamp;
        this.hlcTimestamp = Math.max(this.hlcTimestamp + 1, timestamp);
        this.sequenceNumber++;
        String entry = String.format("[%d | Seq:%d | Action:%s | Status:%s | %s]",
                this.hlcTimestamp, this.sequenceNumber, action, this.status.name(), details);
        if (this.auditTrail == null) {
            this.auditTrail = new ArrayList<>();
        }
        this.auditTrail.add(entry);

        this.stateVectorHash = computeChainedHash(this.stateVectorHash, entry);
    }

    private String computeChainedHash(String prevHash, String transitionData) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(HMAC_KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            String input = (prevHash != null ? prevHash : "GENESIS") + "::" + transitionData;
            byte[] rawHmac = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new RuntimeException("Cryptographic failure in CrossRailStateVector HMAC", e);
        }
    }
}
