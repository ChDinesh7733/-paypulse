package com.paypulse.research.rollback.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "rollback_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RollbackPolicyEntity {

    @Id
    @Column(name = "policy_id", length = 64)
    private String policyId;

    @Column(name = "version", length = 32, nullable = false)
    private String version;

    @Column(name = "name", length = 128, nullable = false)
    private String name;

    @Column(name = "policy_yaml", length = 4000, nullable = false)
    private String policyYaml;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
