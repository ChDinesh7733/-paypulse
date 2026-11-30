package com.paypulse.frontier.pqc.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Comparative telemetry comparing wire footprint across Classical, PQC, and Hybrid suites.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BandwidthOverheadStats implements Serializable {

    private int classicPublicKeyBytes;
    private int classicSignatureBytes;
    private int classicTotalWireBytes;

    private int pqcPublicKeyBytes;
    private int pqcSignatureBytes;
    private int pqcTotalWireBytes;

    private int hybridPublicKeyBytes;
    private int hybridSignatureBytes;
    private int hybridTotalWireBytes;

    private double pqcInflationRatio;
    private double hybridInflationRatio;
    private String analyticalNotes;
}
