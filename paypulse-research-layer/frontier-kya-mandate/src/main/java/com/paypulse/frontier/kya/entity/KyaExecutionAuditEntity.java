package com.paypulse.frontier.kya.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "kya_execution_audits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KyaExecutionAuditEntity {

    @Id
    @Column(length = 64)
    private String auditId;

    @Column(nullable = false, length = 64)
    private String paymentId;

    @Column(nullable = false, length = 64)
    private String leafMandateId;

    @Column(nullable = false, length = 64)
    private String rootPrincipalId;

    @Column(nullable = false, length = 64)
    private String executingAgentId;

    @Column(nullable = false)
    private Integer chainDepth;

    @Column(nullable = false, length = 32)
    private String verdict;

    @Column(nullable = false)
    private Boolean authorized;

    @Column(nullable = false)
    private Double verificationLatencyMs;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String failureReason;

    @Column(nullable = false)
    private Instant evaluatedAt;
}
