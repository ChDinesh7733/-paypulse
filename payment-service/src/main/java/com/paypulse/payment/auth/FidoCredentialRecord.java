package com.paypulse.payment.auth;

/**
 * Record representing a registered hardware-backed FIDO2 / WebAuthn credential.
 */
public record FidoCredentialRecord(
        String credentialId,
        String userId,
        FidoCredentialType credentialType,
        String publicKeyPem,
        long signatureCounter,
        long registeredAtEpochMs,
        long lastUsedAtEpochMs,
        String aaguid
) {
}
