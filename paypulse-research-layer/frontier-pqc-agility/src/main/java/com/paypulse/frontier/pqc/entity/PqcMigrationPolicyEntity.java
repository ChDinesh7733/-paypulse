package com.paypulse.frontier.pqc.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "pqc_migration_policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PqcMigrationPolicyEntity {

    @Id
    @Column(length = 64)
    private String policyId;

    @Column(nullable = false, unique = true, length = 64)
    private String corridor;

    @Column(nullable = false, length = 32)
    private String enforcedSuite;

    @Column(nullable = false)
    private Boolean allowDowngrade;

    @Column(nullable = false)
    private Instant updatedAt;
}
