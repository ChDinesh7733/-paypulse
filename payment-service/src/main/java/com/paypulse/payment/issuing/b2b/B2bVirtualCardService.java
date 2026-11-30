package com.paypulse.payment.issuing.b2b;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class B2bVirtualCardService {

    private static final Logger log = LoggerFactory.getLogger(B2bVirtualCardService.class);

    private final Map<String, B2bVirtualCardRecord> cardRegistry = new ConcurrentHashMap<>();
    private final Map<String, String> tokenToCardIdMap = new ConcurrentHashMap<>();
    private final List<B2bAuthorizationResponse> authorizationAuditLog = new CopyOnWriteArrayList<>();

    public B2bVirtualCardService() {
        seedInitialFleet();
    }

    public synchronized void seedInitialFleet() {
        cardRegistry.clear();
        tokenToCardIdMap.clear();
        authorizationAuditLog.clear();

        // 1. Merchant-Locked Ghost Card: Amazon Web Services (Engineering)
        SpendRulePolicy awsPolicy = new SpendRulePolicy(
            new BigDecimal("10000.00"),
            new BigDecimal("25000.00"),
            new BigDecimal("100000.00"),
            List.of("7372", "5734"), // Computer Programming / SaaS
            Collections.emptyList(),
            "Amazon Web Services",
            true
        );
        registerCard(new B2bVirtualCardRecord(
            "card_b2b_aws_ghost",
            "corp_acct_acme_corp",
            "DevOps Infrastructure Pool",
            "Engineering",
            B2bCardType.MERCHANT_LOCKED_GHOST,
            B2bCardStatus.ACTIVE,
            "4000 1234 5678 9010",
            "tok_b2b_aws_01",
            "12/28",
            awsPolicy,
            new BigDecimal("14250.00"),
            BigDecimal.ZERO,
            new BigDecimal("10750.00"),
            Instant.now().minusSeconds(86400 * 30)
        ));

        // 2. Single-Use Burner Card: Software License Trial (Design)
        SpendRulePolicy burnerPolicy = new SpendRulePolicy(
            new BigDecimal("300.00"),
            new BigDecimal("300.00"),
            new BigDecimal("300.00"),
            Collections.emptyList(),
            Collections.emptyList(),
            null,
            true
        );
        registerCard(new B2bVirtualCardRecord(
            "card_b2b_burner_figma",
            "corp_acct_acme_corp",
            "Sarah Lin (Design Lead)",
            "Product Design",
            B2bCardType.SINGLE_USE_BURNER,
            B2bCardStatus.ACTIVE,
            "4111 2222 3333 4444",
            "tok_b2b_burner_02",
            "06/27",
            burnerPolicy,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            new BigDecimal("300.00"),
            Instant.now().minusSeconds(86400 * 2)
        ));

        // 3. Departmental Corporate Expense Card (Marketing)
        SpendRulePolicy marketingPolicy = new SpendRulePolicy(
            new BigDecimal("5000.00"),
            new BigDecimal("15000.00"),
            new BigDecimal("50000.00"),
            Collections.emptyList(),
            List.of("7995", "5921"), // Block Gambling & Package Liquor
            null,
            false
        );
        registerCard(new B2bVirtualCardRecord(
            "card_b2b_marketing_team",
            "corp_acct_acme_corp",
            "Alex Rivera (Growth VP)",
            "Marketing & Growth",
            B2bCardType.DEPARTMENTAL_EXPENSE,
            B2bCardStatus.ACTIVE,
            "4242 5555 6666 7777",
            "tok_b2b_mkt_03",
            "09/27",
            marketingPolicy,
            new BigDecimal("4200.00"),
            BigDecimal.ZERO,
            new BigDecimal("10800.00"),
            Instant.now().minusSeconds(86400 * 10)
        ));
    }

    private void registerCard(B2bVirtualCardRecord card) {
        cardRegistry.put(card.cardId(), card);
        tokenToCardIdMap.put(card.cardToken(), card.cardId());
    }

    public List<B2bVirtualCardRecord> getAllCards() {
        return new ArrayList<>(cardRegistry.values());
    }

    public Optional<B2bVirtualCardRecord> getCardByToken(String token) {
        String cardId = tokenToCardIdMap.get(token);
        if (cardId == null) return Optional.empty();
        return Optional.ofNullable(cardRegistry.get(cardId));
    }

    public synchronized B2bVirtualCardRecord provisionCard(
        String cardholderName,
        String department,
        B2bCardType cardType,
        SpendRulePolicy policy
    ) {
        String cardId = "card_b2b_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String token = "tok_b2b_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String maskedPan = "4" + (100 + new Random().nextInt(899)) + " " + (1000 + new Random().nextInt(8999)) + " " + (1000 + new Random().nextInt(8999)) + " " + (1000 + new Random().nextInt(8999));

        BigDecimal initialLimit = policy.monthlyVelocityLimit() != null 
            ? policy.monthlyVelocityLimit() 
            : policy.lifetimeSpendCap();

        B2bVirtualCardRecord record = new B2bVirtualCardRecord(
            cardId,
            "corp_acct_acme_corp",
            cardholderName,
            department,
            cardType,
            B2bCardStatus.ACTIVE,
            maskedPan,
            token,
            "12/28",
            policy,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            initialLimit,
            Instant.now()
        );

        registerCard(record);
        log.info("Provisioned B2B Virtual Card: [Id: {} | Type: {} | Holder: {} | Dept: {} | Limit: ${}]",
            cardId, cardType, cardholderName, department, initialLimit);
        return record;
    }

    /**
     * Sub-50ms Real-Time Webhook Authorization Policy Interceptor.
     * Evaluates card state, spend velocities, MCC whitelists, and merchant-lock constraints.
     */
    public synchronized B2bAuthorizationResponse evaluateAuthorization(B2bAuthorizationRequest request) {
        long startMs = System.currentTimeMillis();

        String cardId = tokenToCardIdMap.get(request.cardToken());
        if (cardId == null) {
            return buildDecline("UNKNOWN", "14 (Invalid Card Token)", "Card token not recognized in corporate registry", BigDecimal.ZERO, startMs, null);
        }

        B2bVirtualCardRecord card = cardRegistry.get(cardId);
        if (card == null) {
            return buildDecline(cardId, "14 (Invalid Card)", "Card record missing", BigDecimal.ZERO, startMs, null);
        }

        // 1. Lifecycle Check
        if (card.cardStatus() == B2bCardStatus.BURNED_TERMINATED) {
            return buildDecline(cardId, "54 (Expired / Burned Card)", "Single-use card was previously burned and terminated", card.availableLimit(), startMs, card.cardStatus());
        }
        if (card.cardStatus() == B2bCardStatus.FROZEN) {
            return buildDecline(cardId, "62 (Restricted Card)", "Card is temporarily frozen by corporate finance administrator", card.availableLimit(), startMs, card.cardStatus());
        }
        if (card.cardStatus() == B2bCardStatus.EXPIRED) {
            return buildDecline(cardId, "54 (Expired Card)", "Card validity period expired", card.availableLimit(), startMs, card.cardStatus());
        }

        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        SpendRulePolicy policy = card.spendPolicy();

        // 2. Single-Transaction Ceiling Check
        if (policy.maxSingleTxAmount() != null && amount.compareTo(policy.maxSingleTxAmount()) > 0) {
            return buildDecline(cardId, "51 (Limit Exceeded)", "Amount $" + amount + " exceeds max single-transaction ceiling of $" + policy.maxSingleTxAmount(), card.availableLimit(), startMs, card.cardStatus());
        }

        // 3. Available Limit Check
        if (amount.compareTo(card.availableLimit()) > 0) {
            return buildDecline(cardId, "51 (Insufficient Funds)", "Requested $" + amount + " exceeds remaining available envelope $" + card.availableLimit(), card.availableLimit(), startMs, card.cardStatus());
        }

        // 4. Merchant-Lock Check (Ghost Card)
        if (card.cardType() == B2bCardType.MERCHANT_LOCKED_GHOST && policy.lockedMerchantDescriptor() != null) {
            String locked = policy.lockedMerchantDescriptor().toLowerCase();
            String merchant = request.merchantName() != null ? request.merchantName().toLowerCase() : "";
            if (!merchant.contains(locked)) {
                return buildDecline(cardId, "57 (Not Permitted)", "Merchant descriptor mismatch: Card locked exclusively to '" + policy.lockedMerchantDescriptor() + "' (received: '" + request.merchantName() + "')", card.availableLimit(), startMs, card.cardStatus());
            }
        }

        // 5. MCC Category Whitelist / Blacklist Check
        if (policy.blockedMccList() != null && policy.blockedMccList().contains(request.mcc())) {
            return buildDecline(cardId, "57 (MCC Blocked)", "Transaction blocked under prohibited MCC code: " + request.mcc(), card.availableLimit(), startMs, card.cardStatus());
        }
        if (policy.allowedMccList() != null && !policy.allowedMccList().isEmpty() && !policy.allowedMccList().contains(request.mcc())) {
            return buildDecline(cardId, "57 (MCC Not Whitelisted)", "MCC " + request.mcc() + " not present in approved category whitelist", card.availableLimit(), startMs, card.cardStatus());
        }

        // 6. Approval & State Transition
        BigDecimal newSpend = card.lifetimeSpend().add(amount);
        BigDecimal newAvailable = card.availableLimit().subtract(amount);
        B2bCardStatus postStatus = card.cardType().isAutoBurnOnAuth() ? B2bCardStatus.BURNED_TERMINATED : B2bCardStatus.ACTIVE;

        B2bVirtualCardRecord updatedCard = new B2bVirtualCardRecord(
            card.cardId(),
            card.corporateAccountId(),
            card.cardholderName(),
            card.department(),
            card.cardType(),
            postStatus,
            card.maskedPan(),
            card.cardToken(),
            card.expiryMonthYear(),
            card.spendPolicy(),
            newSpend,
            card.pendingHolds(),
            newAvailable,
            card.createdAt()
        );
        cardRegistry.put(cardId, updatedCard);

        long latency = Math.max(1, System.currentTimeMillis() - startMs);
        String authId = "auth_b2b_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);

        String approvalReason = postStatus == B2bCardStatus.BURNED_TERMINATED 
            ? "Approved (ISO 00) - Single-Use Burner Auto-Terminated"
            : "Approved (ISO 00) - In-Policy Corporate Spend";

        B2bAuthorizationResponse response = new B2bAuthorizationResponse(
            authId,
            cardId,
            "APPROVED",
            "00 (Approved)",
            approvalReason,
            amount,
            newAvailable,
            postStatus,
            latency,
            Instant.now()
        );

        authorizationAuditLog.add(0, response);
        log.info("B2B Authorization Approved: [AuthId: {} | Card: {} | Amt: ${} | Rem: ${} | Status: {} | Latency: {}ms]",
            authId, cardId, amount, newAvailable, postStatus, latency);

        return response;
    }

    private B2bAuthorizationResponse buildDecline(
        String cardId,
        String isoCode,
        String reason,
        BigDecimal availableLimit,
        long startMs,
        B2bCardStatus status
    ) {
        long latency = Math.max(1, System.currentTimeMillis() - startMs);
        String authId = "auth_b2b_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        B2bAuthorizationResponse response = new B2bAuthorizationResponse(
            authId,
            cardId,
            "DECLINED",
            isoCode,
            reason,
            BigDecimal.ZERO,
            availableLimit,
            status != null ? status : B2bCardStatus.ACTIVE,
            latency,
            Instant.now()
        );
        authorizationAuditLog.add(0, response);
        log.warn("B2B Authorization Declined: [AuthId: {} | Card: {} | Code: {} | Reason: {} | Latency: {}ms]",
            authId, cardId, isoCode, reason, latency);
        return response;
    }

    public synchronized B2bVirtualCardRecord updateCardStatus(String cardId, B2bCardStatus newStatus) {
        B2bVirtualCardRecord current = cardRegistry.get(cardId);
        if (current == null) {
            throw new IllegalArgumentException("Card not found: " + cardId);
        }
        B2bVirtualCardRecord updated = new B2bVirtualCardRecord(
            current.cardId(),
            current.corporateAccountId(),
            current.cardholderName(),
            current.department(),
            current.cardType(),
            newStatus,
            current.maskedPan(),
            current.cardToken(),
            current.expiryMonthYear(),
            current.spendPolicy(),
            current.lifetimeSpend(),
            current.pendingHolds(),
            current.availableLimit(),
            current.createdAt()
        );
        cardRegistry.put(cardId, updated);
        log.info("Card {} transitioned to status {}", cardId, newStatus);
        return updated;
    }

    public List<B2bAuthorizationResponse> getAuditLog() {
        return new ArrayList<>(authorizationAuditLog);
    }
}
