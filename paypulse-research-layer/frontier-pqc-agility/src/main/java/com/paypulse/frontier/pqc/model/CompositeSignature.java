package com.paypulse.frontier.pqc.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Digital signature representation across Classic, PQC, or Hybrid composite formats.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompositeSignature implements Serializable {

    private CryptoAlgorithmSuite suite;
    private String classicSignatureHex;
    private String pqcSignatureHex;
    private String payloadSha256;
    private int wireSignatureSizeBytes;
    private Instant signedAt;
}
