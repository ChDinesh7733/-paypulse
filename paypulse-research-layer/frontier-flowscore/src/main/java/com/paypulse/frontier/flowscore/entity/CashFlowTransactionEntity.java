package com.paypulse.frontier.flowscore.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "cashflow_transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CashFlowTransactionEntity {

    @Id
    @Column(length = 64)
    private String transactionId;

    @Column(nullable = false, length = 64)
    private String userId;

    @Column(nullable = false, length = 16)
    private String direction;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 32)
    private String category;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal postBalance;

    @Column(nullable = false)
    private Instant transactionTime;
}
