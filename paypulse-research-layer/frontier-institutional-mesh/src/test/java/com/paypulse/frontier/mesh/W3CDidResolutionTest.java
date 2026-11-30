package com.paypulse.frontier.mesh;

import com.paypulse.frontier.mesh.model.InstitutionalVerifiableCredential;
import com.paypulse.frontier.mesh.model.W3CDidDocument;
import com.paypulse.frontier.mesh.service.W3CDecentralizedIdentifierResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("W3C Decentralized Identifier (DID) & Institutional Credential Tests")
class W3CDidResolutionTest {

    private final W3CDecentralizedIdentifierResolver resolver = new W3CDecentralizedIdentifierResolver();

    @Test
    @DisplayName("Should resolve institutional DID documents according to W3C standard")
    void shouldResolveInstitutionalDid() {
        Optional<W3CDidDocument> doc = resolver.resolveDid("did:paypulse:bank:jpmorgan");
        assertTrue(doc.isPresent());
        assertEquals("did:paypulse:bank:jpmorgan", doc.get().getId());
        assertFalse(doc.get().getVerificationMethod().isEmpty());
        assertTrue(doc.get().getServiceEndpoints().containsKey("settlement"));
    }

    @Test
    @DisplayName("Should retrieve and verify institutional Verifiable Credentials")
    void shouldVerifyInstitutionalCredential() {
        Optional<InstitutionalVerifiableCredential> vc = resolver.getCredentialForDid("did:paypulse:bank:sbi");
        assertTrue(vc.isPresent());
        assertEquals("State Bank of India", vc.get().getInstitutionName());
        assertEquals("335800QG1J47W87Y0978", vc.get().getLei());
        assertTrue(vc.get().isAmlAccreditationValid());
        assertFalse(vc.get().isExpired(System.currentTimeMillis()));

        boolean verified = resolver.verifyCredential("did:paypulse:bank:sbi");
        assertTrue(verified);
    }
}
