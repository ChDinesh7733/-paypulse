package com.paypulse.frontier.kya.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "kya_mandates")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KyaMandateEntity {

    @Id
    @Column(length = 64)
    private String mandateId;

    @Column(length = 64)
    private String parentMandateId;

    @Column(nullable = false, length = 64)
    private String issuerId;

    @Column(nullable = false, length = 64)
    private String subjectAgentId;

    @Column(nullable = false, length = 12)
    private String currency;

    @Column(precision = 19, scale = 4)
    private BigDecimal maxSingleAmount;

    @Column(precision = 19, scale = 4)
    private BigDecimal cumulativeCap;

    @Column(length = 256)
    private String allowedMccList;

    @Column(nullable = false)
    private Instant validFrom;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Integer depth;

    @Column(nullable = false, length = 64)
    private String canonicalDigest;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String issuerSignature;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(nullable = false)
    private Instant createdAt;
}
