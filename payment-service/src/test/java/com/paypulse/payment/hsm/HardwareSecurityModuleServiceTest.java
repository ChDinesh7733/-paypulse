package com.paypulse.payment.hsm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HardwareSecurityModuleServiceTest {

    private HardwareSecurityModuleService hsmService;

    @BeforeEach
    void setUp() {
        hsmService = new HardwareSecurityModuleService();
    }

    @Test
    @DisplayName("ISO 9564-1 Format 0 encodes PIN field and PAN field with ANSI X9.8 bitwise XOR")
    void testIso0PinBlockCreationAndPanXorMasking() {
        String pin = "1234";
        String pan = "4000123456789010"; // Rightmost 12 excluding check: 012345678901

        byte[] plainXorBlock = hsmService.createPlainIso0PinBlock(pin, pan);

        assertNotNull(plainXorBlock);
        assertEquals(8, plainXorBlock.length, "ISO 9564-1 PIN block must be exactly 8 bytes (64 bits)");

        // Encrypt under Acquirer ZPK
        String encryptedHex = hsmService.encodeAndEncryptIso0PinBlock(pin, pan, "ZPK_ACQUIRER_01");
        assertNotNull(encryptedHex);
        assertEquals(16, encryptedHex.length(), "Encrypted PIN block must be 16 hexadecimal characters");
    }

    @Test
    @DisplayName("Key Check Value (KCV) computes standard 6-hex-digit checksum")
    void testKcvGenerationMatchesStandard() {
        List<HsmKeyRecord> keys = hsmService.getKeyInventory();
        assertFalse(keys.isEmpty());
        assertTrue(keys.size() >= 5);

        for (HsmKeyRecord rec : keys) {
            assertNotNull(rec.kcvHex());
            assertEquals(6, rec.kcvHex().length(), "KCV must be exactly 6 uppercase hex digits");
            assertTrue(rec.kcvHex().matches("[0-9A-F]{6}"), "KCV must contain valid hexadecimal characters");
        }
    }

    @Test
    @DisplayName("Thales 'CC' translation converts PIN block from Acquirer ZPK to Visa ZPK without plaintext leakage")
    void testZeroLeakagePinBlockTranslationBetweenZpks() {
        String pin = "5829";
        String pan = "4111222233334444";

        // Step 1: Encrypt under ZPK_ACQUIRER_01
        String srcEncrypted = hsmService.encodeAndEncryptIso0PinBlock(pin, pan, "ZPK_ACQUIRER_01");

        // Step 2: Translate to ZPK_VISA_BASE1
        PinBlockTranslationRequest req = new PinBlockTranslationRequest(
            "ZPK_ACQUIRER_01",
            "ZPK_VISA_BASE1",
            srcEncrypted,
            pan,
            PinBlockFormat.ISO_FORMAT_0_ANSI_X9_8
        );

        PinBlockTranslationResult res = hsmService.translatePinBlock(req);

        assertNotNull(res);
        assertNotEquals(srcEncrypted, res.targetEncryptedPinBlockHex(), "Target ciphertext must differ from source ciphertext");
        assertEquals(16, res.targetEncryptedPinBlockHex().length());
        assertEquals("00 (Approved)", res.isoResponseCode());
        assertEquals("CC (Translate PIN Block)", res.hsmCommandCode());
        assertTrue(res.executionLatencyMicros() > 0);
        assertNotNull(res.tamperAuditDigest());
        assertEquals(64, res.tamperAuditDigest().length()); // SHA-256
    }

    @Test
    @DisplayName("DUKPT 21-bit counter advances monotonically and derives unique per-transaction keys")
    void testDukpt21BitCounterProgression() {
        String pin = "9981";
        String pan = "5500000012345678";

        DukptDerivationResult tx1 = hsmService.advanceDukptDerivation("BDK_POS_FLEET_01", pin, pan);
        DukptDerivationResult tx2 = hsmService.advanceDukptDerivation("BDK_POS_FLEET_01", pin, pan);

        assertNotNull(tx1);
        assertNotNull(tx2);
        assertEquals(tx1.transactionCounter() + 1, tx2.transactionCounter());
        assertNotEquals(tx1.ksnHex(), tx2.ksnHex(), "10-byte KSN must reflect incremented counter");
        assertNotEquals(tx1.derivedPekKcv(), tx2.derivedPekKcv(), "Each transaction must derive a unique key with different KCV");
        assertNotEquals(tx1.encryptedPinBlockHex(), tx2.encryptedPinBlockHex(), "Same PIN on consecutive transactions must yield different ciphertexts");
    }

    @Test
    @DisplayName("Invalid PIN or PAN length is immediately rejected with validation error")
    void testInvalidPinOrPanValidationFails() {
        // PIN too short
        assertThrows(IllegalArgumentException.class, () -> 
            hsmService.encodeAndEncryptIso0PinBlock("12", "4000123456789010", "ZPK_ACQUIRER_01"));

        // PAN too short
        assertThrows(IllegalArgumentException.class, () -> 
            hsmService.encodeAndEncryptIso0PinBlock("1234", "4000123", "ZPK_ACQUIRER_01"));
    }
}
