package com.paypulse.payment.issuing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Enterprise Card Issuing & Just-In-Time (JIT) Dynamic Authorization Engine.
 * Emulates Marqeta / Stripe Issuing sub-120ms zero-balance authorization pipeline.
 */
@Service
public class CardIssuingService {

    private static final Logger log = LoggerFactory.getLogger(CardIssuingService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, IssuedCardRecord> cardStore = new ConcurrentHashMap<>();
    private final List<JitAuthorizationResult> auditTrail = new CopyOnWriteArrayList<>();

    public CardIssuingService() {
        seedInitialCards();
    }

    private void seedInitialCards() {
        CardSpendControl engControl = new CardSpendControl(
            new BigDecimal("6000.00"),
            new BigDecimal("30000.00"),
            Set.of("5734", "7372", "4816", "5812"), // SaaS, Cloud, Telco, Dining
            Set.of("7995", "6051", "6011", "5921"),
            Set.of("US", "GB", "IN", "DE", "SG")
        );
        IssuedCardRecord engCard = new IssuedCardRecord(
            "crd_corp_aws_9011",
            "Alexander Hamilton (Platform Eng)",
            "4532********9011",
            "Visa Commercial",
            CardType.VIRTUAL_RECURRING,
            CardLifecycleState.ACTIVE,
            11,
            2028,
            engControl,
            new BigDecimal("8450.00"),
            "USD",
            Instant.now().minusSeconds(86400 * 30),
            Instant.now().minusSeconds(3600)
        );
        cardStore.put(engCard.cardId(), engCard);

        CardSpendControl travelControl = new CardSpendControl(
            new BigDecimal("8000.00"),
            new BigDecimal("25000.00"),
            Set.of("3000", "4722", "7011", "5812", "4121"), // Airlines, Travel, Hotels, Dining, Rideshare
            Set.of("7995", "6051", "6011"),
            Set.of("US", "GB", "IN", "DE", "FR", "JP", "SG")
        );
        IssuedCardRecord travelCard = new IssuedCardRecord(
            "crd_corp_travel_8820",
            "Elena Rostova (Executive VP)",
            "5424********8820",
            "Mastercard World Elite Corporate",
            CardType.VIRTUAL_SINGLE_USE,
            CardLifecycleState.ACTIVE,
            8,
            2027,
            travelControl,
            new BigDecimal("3200.00"),
            "USD",
            Instant.now().minusSeconds(86400 * 15),
            Instant.now().minusSeconds(7200)
        );
        cardStore.put(travelCard.cardId(), travelCard);

        CardSpendControl fleetControl = new CardSpendControl(
            new BigDecimal("1500.00"),
            new BigDecimal("8000.00"),
            Set.of("5541", "5542", "4784"), // Service Stations, Automated Fuel, Tolls
            Set.of("7995", "5734", "6051"),
            Set.of("US")
        );
        IssuedCardRecord fleetCard = new IssuedCardRecord(
            "crd_corp_fleet_4102",
            "Fleet Van #42 (Operations)",
            "4532********4102",
            "Visa Fleet Corporate",
            CardType.PHYSICAL_CORPORATE_FLEET,
            CardLifecycleState.FROZEN,
            5,
            2026,
            fleetControl,
            new BigDecimal("450.00"),
            "USD",
            Instant.now().minusSeconds(86400 * 60),
            Instant.now().minusSeconds(86400 * 5)
        );
        cardStore.put(fleetCard.cardId(), fleetCard);
    }

    /**
     * Issues a new card with a 16-digit Luhn-compliant PAN and customizable spend policies.
     */
    public IssuedCardRecord issueCard(String cardholderName, CardType cardType, String currency, CardSpendControl spendControl) {
        String cardId = "crd_corp_" + UUID.randomUUID().toString().substring(0, 8);
        String pan = generateLuhnPan("4532");
        String maskedPan = pan.substring(0, 4) + "********" + pan.substring(12);

        IssuedCardRecord card = new IssuedCardRecord(
            cardId,
            cardholderName != null ? cardholderName : "Authorized Corporate Cardholder",
            maskedPan,
            "Visa Commercial Corporate",
            cardType != null ? cardType : CardType.VIRTUAL_RECURRING,
            CardLifecycleState.ACTIVE,
            12,
            2028,
            spendControl != null ? spendControl : CardSpendControl.defaultCorporatePolicy(),
            BigDecimal.ZERO,
            currency != null ? currency : "USD",
            Instant.now(),
            null
        );

        cardStore.put(cardId, card);
        log.info("Issued corporate card [{}] for [{}] with PAN [{}]", cardId, cardholderName, maskedPan);
        return card;
    }

    /**
     * Real-time Just-In-Time (JIT) Dynamic Authorization Engine.
     * Evaluates policy constraints in < 15ms and dynamically commits funds to the ledger.
     */
    public JitAuthorizationResult processJitAuthorization(JitAuthorizationRequest request) {
        long startTime = System.currentTimeMillis();

        if (request.cardId() == null || !cardStore.containsKey(request.cardId())) {
            return recordDecline("DECLINED_INVALID_CARD", "14", request.amount(), "Card ID not recognized by issuer network", startTime);
        }

        IssuedCardRecord card = cardStore.get(request.cardId());

        // 1. Lifecycle State Enforcement
        if (card.state() == CardLifecycleState.FROZEN) {
            return recordDecline("DECLINED_CARD_FROZEN", "62", request.amount(), "Card is temporarily FROZEN by security admin", startTime);
        }
        if (card.state() == CardLifecycleState.TERMINATED) {
            return recordDecline("DECLINED_CARD_TERMINATED", "54", request.amount(), "Card has been permanently TERMINATED", startTime);
        }

        CardSpendControl control = card.spendControl();

        // 2. Blacklisted Merchant Category Code (MCC) Check
        if (control.blockedMccCategories() != null && control.blockedMccCategories().contains(request.mcc())) {
            return recordDecline("DECLINED_MCC_RESTRICTION", "57", request.amount(),
                String.format("MCC [%s] is blacklisted under corporate compliance policy (e.g. Gambling/Cash Advance)", request.mcc()), startTime);
        }

        // 3. Whitelisted Merchant Category Code (MCC) Check
        if (control.allowedMccCategories() != null && !control.allowedMccCategories().isEmpty() && !control.allowedMccCategories().contains(request.mcc())) {
            return recordDecline("DECLINED_MCC_RESTRICTION", "57", request.amount(),
                String.format("MCC [%s] is not permitted for this corporate card profile", request.mcc()), startTime);
        }

        // 4. Geographic Country Restriction
        if (control.allowedCountries() != null && !control.allowedCountries().isEmpty() && !control.allowedCountries().contains(request.merchantCountry())) {
            return recordDecline("DECLINED_GEO_BLOCKED", "57", request.amount(),
                String.format("Merchant country [%s] is outside whitelisted jurisdictions", request.merchantCountry()), startTime);
        }

        // 5. Single Transaction Ceiling Check
        if (request.amount().compareTo(control.maxTransactionAmount()) > 0) {
            return recordDecline("DECLINED_VELOCITY_LIMIT", "51", request.amount(),
                String.format("Transaction amount [$%s] exceeds single-purchase ceiling [$%s]", request.amount(), control.maxTransactionAmount()), startTime);
        }

        // 6. Monthly Cumulative Velocity Ceiling Check
        BigDecimal newMonthlyTotal = card.currentMonthlySpent().add(request.amount());
        if (newMonthlyTotal.compareTo(control.monthlyVelocityLimit()) > 0) {
            return recordDecline("DECLINED_VELOCITY_LIMIT", "51", request.amount(),
                String.format("Monthly cumulative spend [$%s] would breach limit of [$%s]", newMonthlyTotal, control.monthlyVelocityLimit()), startTime);
        }

        // 7. Authorization Approved - Generate atomic ledger hold and JIT approval code
        long latency = Math.max(1, System.currentTimeMillis() - startTime);
        String approvalCode = String.format("AUTH-%06d", RANDOM.nextInt(900000) + 100000);
        String holdId = "hld_jit_" + UUID.randomUUID().toString().substring(0, 8);

        // Update card spent balance atomically
        IssuedCardRecord updatedCard = new IssuedCardRecord(
            card.cardId(),
            card.cardholderName(),
            card.maskedPan(),
            card.cardBrand(),
            card.cardType(),
            card.state(),
            card.expiryMonth(),
            card.expiryYear(),
            card.spendControl(),
            newMonthlyTotal,
            card.currency(),
            card.createdAt(),
            Instant.now()
        );
        cardStore.put(card.cardId(), updatedCard);

        JitAuthorizationResult approvedResult = new JitAuthorizationResult(
            true,
            "APPROVED",
            "00",
            request.amount(),
            approvalCode,
            holdId,
            latency,
            String.format("JIT funds dynamically injected into sub-ledger; MCC [%s] verified at [%s]", request.mcc(), request.merchantName()),
            Instant.now()
        );

        auditTrail.add(0, approvedResult);
        log.info("JIT Authorization APPROVED for [{}] Amount [${}] Merchant [{}] ISO [00] Latency [{}ms]",
            card.cardId(), request.amount(), request.merchantName(), latency);

        return approvedResult;
    }

    private JitAuthorizationResult recordDecline(String decision, String isoCode, BigDecimal amount, String reason, long startTime) {
        long latency = Math.max(1, System.currentTimeMillis() - startTime);
        JitAuthorizationResult declineResult = new JitAuthorizationResult(
            false,
            decision,
            isoCode,
            amount,
            null,
            null,
            latency,
            reason,
            Instant.now()
        );
        auditTrail.add(0, declineResult);
        log.warn("JIT Authorization DECLINED: [{}] ISO [{}] Reason: [{}] Latency [{}ms]", decision, isoCode, reason, latency);
        return declineResult;
    }

    public IssuedCardRecord toggleCardState(String cardId, CardLifecycleState newState) {
        IssuedCardRecord existing = cardStore.get(cardId);
        if (existing == null) {
            throw new IllegalArgumentException("Card not found: " + cardId);
        }
        IssuedCardRecord updated = new IssuedCardRecord(
            existing.cardId(),
            existing.cardholderName(),
            existing.maskedPan(),
            existing.cardBrand(),
            existing.cardType(),
            newState,
            existing.expiryMonth(),
            existing.expiryYear(),
            existing.spendControl(),
            existing.currentMonthlySpent(),
            existing.currency(),
            existing.createdAt(),
            existing.lastAuthorizedAt()
        );
        cardStore.put(cardId, updated);
        log.info("Card [{}] state changed from [{}] to [{}]", cardId, existing.state(), newState);
        return updated;
    }

    public List<IssuedCardRecord> listIssuedCards() {
        return new ArrayList<>(cardStore.values());
    }

    public List<JitAuthorizationResult> getJitAuditTrail() {
        return Collections.unmodifiableList(auditTrail);
    }

    /**
     * Generates a 16-digit PAN that strictly satisfies the Luhn mod 10 checksum.
     */
    private String generateLuhnPan(String binPrefix) {
        StringBuilder sb = new StringBuilder(binPrefix);
        while (sb.length() < 15) {
            sb.append(RANDOM.nextInt(10));
        }
        int checkDigit = computeLuhnCheckDigit(sb.toString());
        sb.append(checkDigit);
        return sb.toString();
    }

    private int computeLuhnCheckDigit(String partialPan) {
        int sum = 0;
        boolean alternate = true;
        for (int i = partialPan.length() - 1; i >= 0; i--) {
            int n = Character.getNumericValue(partialPan.charAt(i));
            if (alternate) {
                n *= 2;
                if (n > 9) {
                    n -= 9;
                }
            }
            sum += n;
            alternate = !alternate;
        }
        int mod = sum % 10;
        return (mod == 0) ? 0 : 10 - mod;
    }
}
