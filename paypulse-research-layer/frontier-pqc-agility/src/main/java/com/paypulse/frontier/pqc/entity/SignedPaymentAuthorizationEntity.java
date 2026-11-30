package com.paypulse.frontier.pqc.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "signed_payment_authorizations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignedPaymentAuthorizationEntity {

    @Id
    @Column(length = 64)
    private String authorizationId;

    @Column(nullable = false, unique = true, length = 64)
    private String paymentReference;

    @Column(nullable = false, length = 64)
    private String corridor;

    @Column(nullable = false, length = 64)
    private String senderId;

    @Column(nullable = false, length = 64)
    private String receiverId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 12)
    private String currency;

    @Column(nullable = false, length = 32)
    private String algorithmSuite;

    @Column(length = 256)
    private String classicSignatureHex;

    @Column(length = 8192)
    private String pqcSignatureHex;

    @Column(nullable = false, length = 64)
    private String payloadSha256;

    @Column(nullable = false, length = 32)
    private String verificationStatus;

    @Column(nullable = false)
    private Integer wirePayloadSizeBytes;

    @Column(nullable = false)
    private Instant signedAt;
}
