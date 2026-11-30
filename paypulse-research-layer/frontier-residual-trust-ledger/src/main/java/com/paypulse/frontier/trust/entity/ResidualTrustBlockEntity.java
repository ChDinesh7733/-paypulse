package com.paypulse.frontier.trust.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "residual_trust_blocks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResidualTrustBlockEntity {

    @Id
    private Long height;

    @Column(nullable = false, length = 64, unique = true)
    private String blockHash;

    @Column(nullable = false, length = 64)
    private String prevHash;

    @Column(nullable = false, length = 64)
    private String proposalId;

    @Column(nullable = false, length = 64)
    private String senderAccountId;

    @Column(nullable = false, length = 64)
    private String receiverAccountId;

    @Column(nullable = false, length = 12)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String vectorClockJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String commitSignaturesJson;

    @Column(nullable = false)
    private Long roundNumber;

    @Column(nullable = false)
    private Instant committedAt;
}
