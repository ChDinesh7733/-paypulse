package com.paypulse.payment.hsm;

public enum KeyType {
    LMK("Local Master Key (Stored strictly in tamper-responsive HSM NVRAM)", "AES-256", "Root Key Protection"),
    ZMK("Zone Master Key (Key-Encrypting Key shared between switches)", "TDES-168 / AES-128", "Interbank Key Exchange"),
    ZPK("Zone PIN Key (Working transit key for ISO 9564 PIN blocks)", "TDES-168", "Transit PIN Encryption"),
    BDK_DUKPT("Base Derivation Key (ANSI X9.24-3 Point-of-Sale Master Key)", "TDES-112", "Terminal DUKPT Derivation"),
    PEK("PIN Encryption Key (Terminal working session key)", "TDES-112", "ATM/POS PIN Capture");

    private final String description;
    private final String algorithm;
    private final String authorizedUsage;

    KeyType(String description, String algorithm, String authorizedUsage) {
        this.description = description;
        this.algorithm = algorithm;
        this.authorizedUsage = authorizedUsage;
    }

    public String getDescription() {
        return description;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public String getAuthorizedUsage() {
        return authorizedUsage;
    }
}
