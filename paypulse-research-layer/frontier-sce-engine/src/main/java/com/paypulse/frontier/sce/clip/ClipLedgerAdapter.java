package com.paypulse.frontier.sce.clip;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class ClipLedgerAdapter {

    // Simulated ledger sovereign node balances & reserve locks
    private final Map<String, BigDecimal> sovereignBalances = new ConcurrentHashMap<>();
    private final Map<String, BigDecimal> lockedReserves = new ConcurrentHashMap<>();
    private final Map<String, ClipMessage> activeIntents = new ConcurrentHashMap<>();

    public ClipLedgerAdapter() {
        // Initialize sovereign institutional ledger accounts
        sovereignBalances.put("LEDGER-CANTON-JPMC:USD", new BigDecimal("100000000.00"));
        sovereignBalances.put("LEDGER-BESU-GOLDMAN:EUR", new BigDecimal("95000000.00"));
        sovereignBalances.put("LEDGER-HYPERLEDGER-CITI:SGD", new BigDecimal("120000000.00"));
        sovereignBalances.put("LEDGER-CORDA-STANDARD-CHARTERED:INR", new BigDecimal("8000000000.00"));
    }

    /**
     * Prepares a bridgeless settlement intent by locking sovereign capital directly
     * on the source ledger.
     * No synthetic or wrapped tokens are minted.
     */
    public ClipMessage prepareBridgelessIntent(String intentId, String sourceLedger, String targetLedger,
            BigDecimal amount, String assetSymbol, String conditionSecret,
            long timeoutDurationMs) {
        String balanceKey = sourceLedger + ":" + assetSymbol;
        BigDecimal currentBalance = sovereignBalances.getOrDefault(balanceKey, BigDecimal.ZERO);
        if (currentBalance.compareTo(amount) < 0) {
            throw new IllegalArgumentException(
                    "Insufficient sovereign ledger liquidity: " + sourceLedger + " for " + amount + " " + assetSymbol);
        }

        // Lock funds on native ledger
        sovereignBalances.put(balanceKey, currentBalance.subtract(amount));
        lockedReserves.merge(balanceKey + ":LOCK:" + intentId, amount, BigDecimal::add);

        String conditionHash = computeSha256(conditionSecret);
        long timeoutEpochMs = System.currentTimeMillis() + timeoutDurationMs;

        ClipMessage message = ClipMessage.builder()
                .intentId(intentId)
                .messageType(ClipMessage.ClipMessageType.INTENT_PREPARE)
                .sourceLedgerId(sourceLedger)
                .destinationLedgerId(targetLedger)
                .amount(amount)
                .assetSymbol(assetSymbol)
                .conditionHash(conditionHash)
                .timeoutEpochMs(timeoutEpochMs)
                .cryptographicAttestation("CLIP_ATTESTATION_SOVEREIGN_NODE[" + sourceLedger + "]::SIG="
                        + computeSha256(intentId + conditionHash))
                .timestamp(System.currentTimeMillis())
                .build();

        activeIntents.put(intentId, message);
        log.info("[CLIP-ADAPTER] Prepared bridgeless intent {} from {} to {}. Locked {} {} natively.",
                intentId, sourceLedger, targetLedger, amount, assetSymbol);
        return message;
    }

    /**
     * Executes atomic settlement release upon revealing the pre-image condition
     * secret before timeout.
     */
    public boolean executeBridgelessSettlement(String intentId, String revealedSecret) {
        ClipMessage message = activeIntents.get(intentId);
        if (message == null) {
            throw new IllegalStateException("Intent not found or already executed: " + intentId);
        }

        if (System.currentTimeMillis() > message.getTimeoutEpochMs()) {
            throw new IllegalStateException("CLIP Intent expired. Atomic settlement aborted for " + intentId);
        }

        String revealedHash = computeSha256(revealedSecret);
        if (!revealedHash.equalsIgnoreCase(message.getConditionHash())) {
            throw new IllegalArgumentException("Invalid cryptographic pre-image condition for intent " + intentId);
        }

        // Credit destination sovereign ledger natively
        String targetBalanceKey = message.getDestinationLedgerId() + ":" + message.getAssetSymbol();
        sovereignBalances.merge(targetBalanceKey, message.getAmount(), BigDecimal::add);

        // Remove source lock
        String sourceLockKey = message.getSourceLedgerId() + ":" + message.getAssetSymbol() + ":LOCK:" + intentId;
        lockedReserves.remove(sourceLockKey);

        message.setMessageType(ClipMessage.ClipMessageType.SETTLEMENT_COMMIT);
        log.info("[CLIP-ADAPTER] Settled bridgeless intent {}. Destination {} credited {} {}.",
                intentId, message.getDestinationLedgerId(), message.getAmount(), message.getAssetSymbol());
        return true;
    }

    /**
     * Compensates and restores sovereign locks if a counterparty or timeout failure occurs.
     */
    public boolean compensateRollback(String intentId) {
        ClipMessage message = activeIntents.get(intentId);
        if (message == null) {
            return false;
        }

        String sourceBalanceKey = message.getSourceLedgerId() + ":" + message.getAssetSymbol();
        String sourceLockKey = sourceBalanceKey + ":LOCK:" + intentId;

        BigDecimal locked = lockedReserves.remove(sourceLockKey);
        if (locked != null && locked.compareTo(BigDecimal.ZERO) > 0) {
            sovereignBalances.merge(sourceBalanceKey, locked, BigDecimal::add);
            message.setMessageType(ClipMessage.ClipMessageType.REVERSAL_COMPENSATION);
            log.warn("[CLIP-ADAPTER] Compensated intent {}. Restored {} {} to {}.",
                    intentId, locked, message.getAssetSymbol(), message.getSourceLedgerId());
            return true;
        }
        return false;
    }

    public BigDecimal getBalance(String ledgerId, String assetSymbol) {
        return sovereignBalances.getOrDefault(ledgerId + ":" + assetSymbol, BigDecimal.ZERO);
    }

    private String computeSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 unavailable", e);
        }
    }
}
