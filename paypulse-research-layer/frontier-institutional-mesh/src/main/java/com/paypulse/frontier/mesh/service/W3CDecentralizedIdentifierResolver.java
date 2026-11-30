package com.paypulse.frontier.mesh.service;

import com.paypulse.frontier.mesh.model.InstitutionalVerifiableCredential;
import com.paypulse.frontier.mesh.model.W3CDidDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class W3CDecentralizedIdentifierResolver {

    private final Map<String, W3CDidDocument> didRegistry = new ConcurrentHashMap<>();
    private final Map<String, InstitutionalVerifiableCredential> vcRegistry = new ConcurrentHashMap<>();

    public W3CDecentralizedIdentifierResolver() {
        seedCanonicalInstitutionalDids();
    }

    private void seedCanonicalInstitutionalDids() {
        long now = System.currentTimeMillis();

        // 1. JPMorgan Chase
        registerDid("did:paypulse:bank:jpmorgan", "JPMorgan Chase & Co.", "7H6GLXDRUGQFU57RNE97", "US", "FED-OCC-1234");
        // 2. Goldman Sachs
        registerDid("did:paypulse:bank:goldmansachs", "The Goldman Sachs Group", "784F5XWPLTWKTBV3E584", "US", "FED-OCC-5678");
        // 3. State Bank of India
        registerDid("did:paypulse:bank:sbi", "State Bank of India", "335800QG1J47W87Y0978", "RBI", "RBI-BANK-0001");
        // 4. DBS Bank Singapore
        registerDid("did:paypulse:bank:dbs", "DBS Bank Singapore", "549300DC667D33967814", "MAS", "MAS-PSA-9999");
    }

    public void registerDid(String did, String name, String lei, String jurisdiction, String licenseId) {
        long now = System.currentTimeMillis();
        W3CDidDocument doc = W3CDidDocument.builder()
                .id(did)
                .controller(did)
                .verificationMethod(List.of(
                        new W3CDidDocument.VerificationMethod(did + "#key-1", "Ed25519VerificationKey2020", did, "z6MkuS...pubkey")
                ))
                .authentication(List.of(did + "#key-1"))
                .serviceEndpoints(Map.of("settlement", "https://settlement." + did.substring(18) + ".bank/api"))
                .created(now)
                .updated(now)
                .build();
        didRegistry.put(did, doc);

        InstitutionalVerifiableCredential vc = InstitutionalVerifiableCredential.builder()
                .id("VC-" + UUID.randomUUID().toString().substring(0, 8))
                .issuerDid("did:paypulse:authority:gleif")
                .subjectDid(did)
                .institutionName(name)
                .lei(lei)
                .jurisdiction(jurisdiction)
                .bankingLicenseId(licenseId)
                .amlAccreditationValid(true)
                .issuanceTimestamp(now)
                .expirationTimestamp(now + (365L * 24 * 3600 * 1000))
                .proofSignature("SIG_GLEIF_VERIFIED_" + lei)
                .build();
        vcRegistry.put(did, vc);
    }

    public Optional<W3CDidDocument> resolveDid(String did) {
        return Optional.ofNullable(didRegistry.get(did));
    }

    public Optional<InstitutionalVerifiableCredential> getCredentialForDid(String did) {
        return Optional.ofNullable(vcRegistry.get(did));
    }

    public boolean verifyCredential(String did) {
        InstitutionalVerifiableCredential vc = vcRegistry.get(did);
        if (vc == null) {
            return false;
        }
        return !vc.isExpired(System.currentTimeMillis()) && vc.isAmlAccreditationValid();
    }
}
