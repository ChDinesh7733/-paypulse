package com.paypulse.frontier.kya.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "kya_revocations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KyaRevocationEntity {

    @Id
    @Column(length = 64)
    private String revocationId;

    @Column(nullable = false, length = 64, unique = true)
    private String mandateId;

    @Column(nullable = false, length = 64)
    private String revokedBy;

    @Column(length = 256)
    private String reason;

    @Column(nullable = false)
    private Instant revokedAt;
}
