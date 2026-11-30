package com.paypulse.frontier.pqc.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Key pair holding keys for classical, post-quantum, or hybrid composite suites.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompositeKeyPair implements Serializable {

    private String participantId;
    private CryptoAlgorithmSuite suite;
    private String classicPublicKeyHex;
    private String classicPrivateKeyHex;
    private String pqcPublicKeyHex;
    private String pqcPrivateKeyHex;
    private int combinedPublicKeySizeBytes;
}
