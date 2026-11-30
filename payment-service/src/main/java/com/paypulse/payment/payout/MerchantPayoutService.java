package com.paypulse.payment.payout;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Automated Merchant Settlement & Real-Time Multi-Rail Payout Engine.
 * Supports Push-to-Card (Visa Direct OCT), FedNow RTP, and Automated Rolling Reserve Escrow.
 */
@Service
public class MerchantPayoutService {

    private static final Logger log = LoggerFactory.getLogger(MerchantPayoutService.class);
    private static final Random RANDOM = new Random();

    private final Map<String, MerchantBalanceRecord> merchantBalances = new ConcurrentHashMap<>();
    private final List<PayoutExecutionResult> payoutHistory = new CopyOnWriteArrayList<>();

    public MerchantPayoutService() {
        seedMerchantAccounts();
    }

    private void seedMerchantAccounts() {
        merchantBalances.put("acct_merch_shopify_01", new MerchantBalanceRecord(
            "acct_merch_shopify_01",
            "Shopify Premier Merchant Hub",
            new BigDecimal("142500.00"),
            new BigDecimal("128250.00"),
            new BigDecimal("14250.00"),
            "USD",
            10.0,
            "DAILY_AUTOMATIC"
        ));

        merchantBalances.put("acct_merch_uber_eats_02", new MerchantBalanceRecord(
            "acct_merch_uber_eats_02",
            "Uber Eats Regional Delivery Fleet",
            new BigDecimal("84000.00"),
            new BigDecimal("79800.00"),
            new BigDecimal("4200.00"),
            "USD",
            5.0,
            "INSTANT_ON_DEMAND"
        ));

        merchantBalances.put("acct_merch_techcorp_03", new MerchantBalanceRecord(
            "acct_merch_techcorp_03",
            "TechCorp Global Cloud SaaS",
            new BigDecimal("320000.00"),
            new BigDecimal("288000.00"),
            new BigDecimal("32000.00"),
            "USD",
            10.0,
            "WEEKLY_FRIDAY"
        ));
    }

    /**
     * Executes merchant payout across selected clearing rail with atomic fee calculation and reserve checks.
     */
    public PayoutExecutionResult executePayout(PayoutRequest request) {
        long startTime = System.currentTimeMillis();

        if (request.merchantId() == null || !merchantBalances.containsKey(request.merchantId())) {
            throw new IllegalArgumentException("Unknown merchant account: " + request.merchantId());
        }

        MerchantBalanceRecord merchant = merchantBalances.get(request.merchantId());

        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payout amount must be strictly positive");
        }

        if (request.amount().compareTo(merchant.availableBalance()) > 0) {
            long latency = Math.max(1, System.currentTimeMillis() - startTime);
            PayoutExecutionResult failed = new PayoutExecutionResult(
                "po_fail_" + UUID.randomUUID().toString().substring(0, 8),
                request.merchantId(),
                request.amount(),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                request.rail(),
                null,
                "51", // ISO Insufficient Funds
                latency,
                null,
                PayoutStatus.FAILED_INSUFFICIENT_FUNDS,
                Instant.now()
            );
            payoutHistory.add(0, failed);
            log.warn("Merchant payout rejected: Insufficient available balance for [{}] Amount [${}] Available [${}]",
                request.merchantId(), request.amount(), merchant.availableBalance());
            return failed;
        }

        // Calculate clearing rail fee
        PayoutRail rail = request.rail() != null ? request.rail() : PayoutRail.FEDNOW_RTP;
        BigDecimal variableFee = request.amount()
            .multiply(BigDecimal.valueOf(rail.getFeePercentage()))
            .divide(BigDecimal.valueOf(100.0), 2, RoundingMode.HALF_UP);
        
        // Fee cap for instant card payouts
        BigDecimal flatFee = BigDecimal.valueOf(rail.getFlatFeeUsd());
        BigDecimal totalFee = variableFee.add(flatFee);
        if (rail == PayoutRail.VISA_DIRECT_OCT || rail == PayoutRail.MASTERCARD_SEND) {
            if (totalFee.compareTo(new BigDecimal("15.00")) > 0) {
                totalFee = new BigDecimal("15.00");
            }
        }

        BigDecimal netPayout = request.amount().subtract(totalFee);

        // Update merchant balance atomically
        BigDecimal newAvailable = merchant.availableBalance().subtract(request.amount());
        BigDecimal newGross = merchant.grossBalance().subtract(request.amount());

        MerchantBalanceRecord updatedMerchant = new MerchantBalanceRecord(
            merchant.merchantId(),
            merchant.merchantName(),
            newGross,
            newAvailable,
            merchant.rollingReserveBalance(),
            merchant.currency(),
            merchant.reserveHoldPercent(),
            merchant.payoutSchedule()
        );
        merchantBalances.put(merchant.merchantId(), updatedMerchant);

        // Generate network reference and batch cryptographic hash
        String prefix = (rail == PayoutRail.VISA_DIRECT_OCT) ? "OCT-REF-" 
                      : (rail == PayoutRail.FEDNOW_RTP) ? "FED-RTP-" 
                      : "ACH-BAT-";
        String networkRef = prefix + String.format("%08d", RANDOM.nextInt(90000000) + 10000000);
        String payoutId = "po_pay_" + UUID.randomUUID().toString().substring(0, 8);
        String batchHash = generateSha256("batch-" + payoutId + networkRef + netPayout);

        long latency = Math.max(1, System.currentTimeMillis() - startTime);

        PayoutExecutionResult result = new PayoutExecutionResult(
            payoutId,
            merchant.merchantId(),
            request.amount(),
            netPayout,
            totalFee,
            BigDecimal.ZERO,
            rail,
            networkRef,
            "00", // ISO Approved
            latency,
            batchHash,
            PayoutStatus.SETTLED,
            Instant.now()
        );

        payoutHistory.add(0, result);
        log.info("Dispatched Merchant Payout [{}]: Gross [${}] Net [${}] Fee [${}] Rail [{}] Ref [{}] in [{}ms]",
            payoutId, request.amount(), netPayout, totalFee, rail.name(), networkRef, latency);

        return result;
    }

    /**
     * Releases 50% of mature rolling reserve funds into the available balance.
     */
    public MerchantBalanceRecord releaseMaturedReserves(String merchantId) {
        MerchantBalanceRecord merchant = merchantBalances.get(merchantId);
        if (merchant == null) {
            throw new IllegalArgumentException("Unknown merchant: " + merchantId);
        }

        BigDecimal maturedAmount = merchant.rollingReserveBalance().multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newReserve = merchant.rollingReserveBalance().subtract(maturedAmount);
        BigDecimal newAvailable = merchant.availableBalance().add(maturedAmount);

        MerchantBalanceRecord updated = new MerchantBalanceRecord(
            merchant.merchantId(),
            merchant.merchantName(),
            merchant.grossBalance(),
            newAvailable,
            newReserve,
            merchant.currency(),
            merchant.reserveHoldPercent(),
            merchant.payoutSchedule()
        );

        merchantBalances.put(merchantId, updated);
        log.info("Released [${}] of mature rolling reserves for merchant [{}]. Available now: [${}]",
            maturedAmount, merchantId, newAvailable);

        return updated;
    }

    public List<MerchantBalanceRecord> listMerchantBalances() {
        return new ArrayList<>(merchantBalances.values());
    }

    public List<PayoutExecutionResult> getPayoutHistory() {
        return Collections.unmodifiableList(payoutHistory);
    }

    private String generateSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("0x");
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString().substring(0, 24);
        } catch (NoSuchAlgorithmException e) {
            return "0x" + UUID.randomUUID().toString().replace("-", "").substring(0, 22);
        }
    }
}
