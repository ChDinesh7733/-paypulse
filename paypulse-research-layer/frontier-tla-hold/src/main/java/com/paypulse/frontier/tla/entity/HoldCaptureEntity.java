package com.paypulse.frontier.tla.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "hold_captures")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldCaptureEntity {

    @Id
    @Column(length = 64)
    private String captureId;

    @Column(nullable = false, length = 64)
    private String holdId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal captureAmount;

    @Column(nullable = false)
    private Boolean isFinalCapture;

    @Column(nullable = false)
    private Instant capturedAt;
}
