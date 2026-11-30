package com.paypulse.payment.auth;

/**
 * Supported hardware-backed FIDO2 / WebAuthn authenticators.
 */
public enum FidoCredentialType {
    /** Dedicated USB/NFC Hardware Security Token (FIDO2 L3 Certified) */
    YUBIKEY_HARDWARE_TOKEN,

    /** Apple Secure Enclave Biometrics (Touch ID / Face ID) */
    APPLE_TOUCH_ID_ENCLAVE,

    /** Windows Hello Hardware TPM 2.0 Biometrics */
    WINDOWS_HELLO_TPM
}
