package com.paypulse.frontier.mesh.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class W3CDidDocument {
    private String id;                         // e.g. "did:paypulse:bank:jpmorgan"
    private String controller;                 // Controller DID
    private List<VerificationMethod> verificationMethod;
    private List<String> authentication;
    private Map<String, String> serviceEndpoints;
    private long created;
    private long updated;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerificationMethod {
        private String id;
        private String type;                   // "Ed25519VerificationKey2020" or "JsonWebKey2020"
        private String controller;
        private String publicKeyMultibase;
    }
}
