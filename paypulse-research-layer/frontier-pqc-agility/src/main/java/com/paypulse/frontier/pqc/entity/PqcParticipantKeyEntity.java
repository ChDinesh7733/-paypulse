package com.paypulse.frontier.pqc.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "pqc_participant_keys")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PqcParticipantKeyEntity {

    @Id
    @Column(length = 64)
    private String participantId;

    @Column(nullable = false, length = 128)
    private String participantName;

    @Column(nullable = false, length = 32)
    private String activeSuite;

    @Column(length = 128)
    private String classicPublicKeyHex;

    @Column(length = 128)
    private String classicPrivateKeyHex;

    @Column(length = 4096)
    private String pqcPublicKeyHex;

    @Column(length = 8192)
    private String pqcPrivateKeyHex;

    @Column(nullable = false, length = 32)
    private String keyStatus;

    @Column(nullable = false)
    private Instant createdAt;
}
