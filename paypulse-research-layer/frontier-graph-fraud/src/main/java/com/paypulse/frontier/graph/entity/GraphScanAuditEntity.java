package com.paypulse.frontier.graph.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "graph_scan_audits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GraphScanAuditEntity {

    @Id
    @Column(length = 64)
    private String scanId;

    @Column(nullable = false, length = 64)
    private String transactionId;

    @Column(nullable = false, length = 64)
    private String sourceAccount;

    @Column(nullable = false, length = 64)
    private String targetAccount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false)
    private Boolean cycleDetected;

    @Column(length = 64)
    private String ringId;

    @Column(nullable = false)
    private Double scanLatencyMs;

    @Column(nullable = false)
    private Instant scannedAt;
}
