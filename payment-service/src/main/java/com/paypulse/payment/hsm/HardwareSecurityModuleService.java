package com.paypulse.payment.hsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class HardwareSecurityModuleService {

    private static final Logger log = LoggerFactory.getLogger(HardwareSecurityModuleService.class);

    private final Map<String, HsmKeyRecord> keyInventory = new ConcurrentHashMap<>();
    private final Map<String, byte[]> rawKeyStore = new ConcurrentHashMap<>(); // Emulates secure HSM key vault
    private final List<PinBlockTranslationResult> translationAuditLog = new CopyOnWriteArrayList<>();
    private final AtomicLong dukptCounter = new AtomicLong(1048576); // 21-bit counter baseline

    public HardwareSecurityModuleService() {
        seedInitialKeys();
    }

    public synchronized void seedInitialKeys() {
        keyInventory.clear();
        rawKeyStore.clear();

        // 1. LMK (Local Master Key - 24 bytes / 192 bits for 3DES / 256 for AES)
        byte[] lmkBytes = hexToBytes("0123456789ABCDEFFEDCBA98765432100123456789ABCDEF");
        registerKey("LMK_ROOT_MASTER", "PayPulse HSM LMK (Local Master Key)", KeyType.LMK, lmkBytes, "Internal Key Vault Encryption");

        // 2. ZMK (Zone Master Key for Visa Base I)
        byte[] zmkVisaBytes = hexToBytes("111122223333444455556666777788881111222233334444");
        registerKey("ZMK_VISA_BASE1", "Visa Base I Zone Master Key", KeyType.ZMK, zmkVisaBytes, "Zone Key Exchange");

        // 3. ZPK (Zone PIN Key - PayPulse Acquirer Switch)
        byte[] zpkAcqBytes = hexToBytes("2B7E151628AED2A6ABF7158809CF4F3C2B7E151628AED2A6");
        registerKey("ZPK_ACQUIRER_01", "PayPulse Terminal Ingress ZPK", KeyType.ZPK, zpkAcqBytes, "ATM/POS PIN Block Transit");

        // 4. ZPK (Zone PIN Key - Visa Global Clearing Switch)
        byte[] zpkVisaBytes = hexToBytes("8E73B0F7DA0E6452C810F32B809079E58E73B0F7DA0E6452");
        registerKey("ZPK_VISA_BASE1", "Visa Base I Interbank Transit ZPK", KeyType.ZPK, zpkVisaBytes, "Scheme PIN Verification");

        // 5. BDK (DUKPT Base Derivation Key)
        byte[] bdkBytes = hexToBytes("0123456789ABCDEFFEDCBA98765432100123456789ABCDEF");
        registerKey("BDK_POS_FLEET_01", "Acquiring POS Terminal Fleet BDK", KeyType.BDK_DUKPT, bdkBytes, "ANSI X9.24 DUKPT Derivation");
    }

    private void registerKey(String keyId, String label, KeyType type, byte[] rawKey, String usage) {
        String kcv = calculateKcv(rawKey);
        String keyUnderLmkHex = bytesToHex(rawKey); // In real HSM, encrypted under LMK
        HsmKeyRecord record = new HsmKeyRecord(
            keyId,
            label,
            type,
            type.getAlgorithm(),
            keyUnderLmkHex,
            kcv,
            usage,
            "ACTIVE",
            Instant.now()
        );
        keyInventory.put(keyId, record);
        rawKeyStore.put(keyId, rawKey);
    }

    /**
     * Calculates 6-hex-digit Key Check Value (KCV) by encrypting 8 bytes of zeroes under 3DES.
     */
    public String calculateKcv(byte[] keyBytes) {
        try {
            Cipher cipher = Cipher.getInstance("DESede/ECB/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(ensure24Bytes(keyBytes), "DESede");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            byte[] zeros = new byte[8];
            byte[] encrypted = cipher.doFinal(zeros);
            return bytesToHex(encrypted).substring(0, 6).toUpperCase();
        } catch (Exception e) {
            log.error("KCV computation error", e);
            return "000000";
        }
    }

    /**
     * Encodes and encrypts an ISO 9564-1 Format 0 (ANSI X9.8) PIN Block under the specified ZPK.
     */
    public String encodeAndEncryptIso0PinBlock(String clearPin, String pan, String zpkId) {
        byte[] rawPinBlock = createPlainIso0PinBlock(clearPin, pan);
        byte[] zpkBytes = rawKeyStore.get(zpkId);
        if (zpkBytes == null) {
            throw new IllegalArgumentException("ZPK not found in HSM key store: " + zpkId);
        }

        try {
            Cipher cipher = Cipher.getInstance("DESede/ECB/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(ensure24Bytes(zpkBytes), "DESede");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            byte[] encryptedBlock = cipher.doFinal(rawPinBlock);
            return bytesToHex(encryptedBlock).toUpperCase();
        } catch (Exception e) {
            throw new RuntimeException("ISO-0 PIN block encryption failed", e);
        }
    }

    /**
     * Constructs a plaintext 16-hex-character ISO 9564-1 Format 0 PIN block:
     * PIN Field: 0 + L + PIN + F...
     * PAN Field: 0000 + 12 rightmost PAN digits excluding check digit
     * Result: PIN Field XOR PAN Field
     */
    public byte[] createPlainIso0PinBlock(String clearPin, String pan) {
        if (clearPin == null || clearPin.length() < 4 || clearPin.length() > 12) {
            throw new IllegalArgumentException("PIN length must be between 4 and 12 digits: " + clearPin);
        }
        if (pan == null || pan.length() < 13) {
            throw new IllegalArgumentException("PAN length must be at least 13 digits: " + pan);
        }

        // 1. PIN Field (16 hex chars)
        StringBuilder pinFieldStr = new StringBuilder();
        pinFieldStr.append("0"); // Format 0 control digit
        pinFieldStr.append(Integer.toHexString(clearPin.length())); // PIN Length
        pinFieldStr.append(clearPin);
        while (pinFieldStr.length() < 16) {
            pinFieldStr.append("F");
        }
        byte[] pinFieldBytes = hexToBytes(pinFieldStr.toString());

        // 2. PAN Field (16 hex chars = 4 zeros + 12 rightmost PAN digits excluding check digit)
        String panClean = pan.replaceAll("[^0-9]", "");
        String pan12 = panClean.substring(panClean.length() - 13, panClean.length() - 1);
        String panFieldStr = "0000" + pan12;
        byte[] panFieldBytes = hexToBytes(panFieldStr);

        // 3. Bitwise XOR
        byte[] xorBlock = new byte[8];
        for (int i = 0; i < 8; i++) {
            xorBlock[i] = (byte) (pinFieldBytes[i] ^ panFieldBytes[i]);
        }
        return xorBlock;
    }

    /**
     * Executes Thales HSM 'CC' Command:
     * Translates an encrypted PIN block from Source ZPK into Target ZPK without clear PIN exposure.
     */
    public synchronized PinBlockTranslationResult translatePinBlock(PinBlockTranslationRequest request) {
        long startMicros = System.nanoTime() / 1000;

        byte[] srcZpk = rawKeyStore.get(request.sourceZpkId());
        byte[] dstZpk = rawKeyStore.get(request.targetZpkId());

        if (srcZpk == null || dstZpk == null) {
            throw new IllegalArgumentException("Invalid source or destination ZPK key ID");
        }

        byte[] srcEncryptedBytes = hexToBytes(request.sourceEncryptedPinBlockHex());
        byte[] dstEncryptedBytes;

        try {
            // Decrypt inside HSM boundary
            Cipher decryptCipher = Cipher.getInstance("DESede/ECB/NoPadding");
            decryptCipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(ensure24Bytes(srcZpk), "DESede"));
            byte[] intermediatePlainXorBlock = decryptCipher.doFinal(srcEncryptedBytes);

            // Immediately re-encrypt under destination ZPK
            Cipher encryptCipher = Cipher.getInstance("DESede/ECB/NoPadding");
            encryptCipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(ensure24Bytes(dstZpk), "DESede"));
            dstEncryptedBytes = encryptCipher.doFinal(intermediatePlainXorBlock);

            // Wipe temporary memory
            Arrays.fill(intermediatePlainXorBlock, (byte) 0);
        } catch (Exception e) {
            throw new RuntimeException("HSM PIN translation operation failed", e);
        }

        long endMicros = System.nanoTime() / 1000;
        long latencyMicros = Math.max(1, endMicros - startMicros);

        String translationId = "hsm_xlat_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String targetEncryptedHex = bytesToHex(dstEncryptedBytes).toUpperCase();
        String panMasked = maskPan(request.panAccount());

        HsmKeyRecord srcRec = keyInventory.get(request.sourceZpkId());
        HsmKeyRecord dstRec = keyInventory.get(request.targetZpkId());

        String auditDigest = computeSha256(translationId + targetEncryptedHex + srcRec.kcvHex() + dstRec.kcvHex());

        PinBlockTranslationResult result = new PinBlockTranslationResult(
            translationId,
            request.sourceZpkId(),
            srcRec.kcvHex(),
            request.targetZpkId(),
            dstRec.kcvHex(),
            request.sourceEncryptedPinBlockHex().toUpperCase(),
            targetEncryptedHex,
            panMasked,
            request.format(),
            "CC (Translate PIN Block)",
            latencyMicros,
            "00 (Approved)",
            auditDigest,
            Instant.now()
        );

        translationAuditLog.add(0, result);
        log.info("HSM PIN Translation Success: [Id: {} | Src: {} (KCV: {}) -> Dst: {} (KCV: {}) | Latency: {}µs]",
            translationId, request.sourceZpkId(), srcRec.kcvHex(), request.targetZpkId(), dstRec.kcvHex(), latencyMicros);

        return result;
    }

    /**
     * DUKPT (ANSI X9.24-3): Derives transaction key for POS terminal using 21-bit counter.
     */
    public synchronized DukptDerivationResult advanceDukptDerivation(String bdkId, String clearPin, String pan) {
        HsmKeyRecord bdkRec = keyInventory.get(bdkId);
        if (bdkRec == null) {
            throw new IllegalArgumentException("BDK not found: " + bdkId);
        }

        long counter = dukptCounter.incrementAndGet();
        // 10-byte KSN: 59-bit Key Set ID (e.g. FFFF987654) + 21-bit Counter
        String baseKsnHex = "FFFF987654";
        String counterHex = String.format("%06X", counter & 0x1FFFFF); // 21 bits max (0x1FFFFF)
        String fullKsn = baseKsnHex + counterHex;

        // Derive pseudo transaction key: BDK XOR Counter
        byte[] bdkBytes = rawKeyStore.get(bdkId);
        byte[] derivedPek = Arrays.copyOf(bdkBytes, 24);
        derivedPek[23] = (byte) (derivedPek[23] ^ (counter & 0xFF));
        derivedPek[22] = (byte) (derivedPek[22] ^ ((counter >> 8) & 0xFF));

        String pekKcv = calculateKcv(derivedPek);

        // Encrypt PIN block under derived PEK
        byte[] plainPinBlock = createPlainIso0PinBlock(clearPin, pan);
        byte[] encryptedPinBlock;
        try {
            Cipher cipher = Cipher.getInstance("DESede/ECB/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(ensure24Bytes(derivedPek), "DESede"));
            encryptedPinBlock = cipher.doFinal(plainPinBlock);
        } catch (Exception e) {
            throw new RuntimeException("DUKPT PIN block encryption failed", e);
        }

        return new DukptDerivationResult(
            bdkId,
            fullKsn,
            counter,
            pekKcv,
            bytesToHex(encryptedPinBlock).toUpperCase(),
            Instant.now()
        );
    }

    public List<HsmKeyRecord> getKeyInventory() {
        return new ArrayList<>(keyInventory.values());
    }

    public List<PinBlockTranslationResult> getAuditLog() {
        return new ArrayList<>(translationAuditLog);
    }

    private byte[] ensure24Bytes(byte[] key) {
        if (key.length == 24) return key;
        if (key.length == 16) {
            byte[] extended = new byte[24];
            System.arraycopy(key, 0, extended, 0, 16);
            System.arraycopy(key, 0, extended, 16, 8); // Duplicate first 8 bytes for 2-key 3DES
            return extended;
        }
        return Arrays.copyOf(key, 24);
    }

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 10) return "XXXX-XXXX";
        return pan.substring(0, 6) + "******" + pan.substring(pan.length() - 4);
    }

    private byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                                 + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    private String computeSha256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString().toUpperCase();
        } catch (Exception e) {
            return "DIGEST_ERROR";
        }
    }
}
