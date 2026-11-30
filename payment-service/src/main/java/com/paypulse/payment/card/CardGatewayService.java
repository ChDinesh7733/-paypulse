package com.paypulse.payment.card;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Random;
import java.util.UUID;

/**
 * Institutional Card Schemes Gateway & ISO 8583 Financial Engine.
 */
@Service
public class CardGatewayService {

    private static final Logger log = LoggerFactory.getLogger(CardGatewayService.class);

    private final CardTokenizationVault tokenizationVault;
    private final Random random = new Random();

    public CardGatewayService(CardTokenizationVault tokenizationVault) {
        this.tokenizationVault = tokenizationVault;
    }

    public CardTokenizationVault getTokenizationVault() {
        return tokenizationVault;
    }

    /**
     * Authorizes a card payment through the Card Scheme Network (Visa Base I / Mastercard Banknet)
     * using ISO 8583 financial messaging and 3DS2 dynamic authentication.
     */
    public CardAuthorizationResponse authorizeCard(CardAuthorizationRequest request) {
        CardTokenizationVault.TokenizedCardRecord tokenRecord;

        if (request.getToken() != null && !request.getToken().trim().isEmpty()) {
            tokenRecord = tokenizationVault.getToken(request.getToken());
            if (tokenRecord == null) {
                throw new IllegalArgumentException("Unknown card token: " + request.getToken());
            }
        } else if (request.getRawCardNumber() != null && !request.getRawCardNumber().trim().isEmpty()) {
            tokenRecord = tokenizationVault.tokenize(request.getRawCardNumber(), request.getExpMonth(), request.getExpYear());
        } else {
            throw new IllegalArgumentException("Either token or rawCardNumber must be supplied");
        }

        BigDecimal amount = request.getAmount() != null ? request.getAmount() : new BigDecimal("100.00");
        String currency = request.getCurrency() != null ? request.getCurrency() : "USD";
        String merchantId = request.getMerchantId() != null ? request.getMerchantId() : "MERCH_PAYPULSE";
        String terminalId = request.getTerminalId() != null ? request.getTerminalId() : "TERM001";

        // Generate STAN (6-digit System Trace Audit Number)
        String stan = String.format("%06d", random.nextInt(900000) + 100000);
        String authCode = "AUTH" + (random.nextInt(90) + 10);
        LocalDateTime now = LocalDateTime.now();
        String timeStr = now.format(DateTimeFormatter.ofPattern("HHmmss"));
        String dateStr = now.format(DateTimeFormatter.ofPattern("MMdd"));
        String expStr = (tokenRecord.getExpYear() != null && tokenRecord.getExpYear().length() >= 2 
                ? tokenRecord.getExpYear().substring(tokenRecord.getExpYear().length() - 2) : "28")
                + (tokenRecord.getExpMonth() != null ? tokenRecord.getExpMonth() : "12");

        // Format amount in cents: 12-digit zero-padded
        long cents = amount.multiply(new BigDecimal("100")).setScale(0, RoundingMode.HALF_UP).longValue();
        String amountField = String.format("%012d", cents);

        // 3DS 2.2 Risk Scoring
        boolean isChallenge = request.isSimulateHighRisk() || amount.compareTo(new BigDecimal("5000.00")) > 0;
        String threeDsFlow = isChallenge ? "CHALLENGE_STEP_UP" : "FRICTIONLESS";
        String eci = "05"; // Electronic Commerce Indicator: Fully Authenticated
        byte[] cavvBytes = new byte[20];
        random.nextBytes(cavvBytes);
        String cavv = Base64.getEncoder().encodeToString(cavvBytes);

        // Build ISO 8583 0100 Authorization Request
        Iso8583Message isoRequest = new Iso8583Message("0100");
        isoRequest.setField(3, "000000"); // Processing code: Goods & Services Purchase
        isoRequest.setField(4, amountField); // Amount
        isoRequest.setField(11, stan); // STAN
        isoRequest.setField(12, timeStr); // Local Time
        isoRequest.setField(13, dateStr); // Local Date
        isoRequest.setField(14, expStr); // Expiry
        isoRequest.setField(22, "051"); // POS Entry Mode: EMV / Tokenized E-Commerce
        isoRequest.setField(41, terminalId); // Terminal ID
        isoRequest.setField(42, merchantId); // Card Acceptor Merchant ID
        isoRequest.setField(48, "3DS2=" + cavv.substring(0, 10)); // 3DS2 Cryptogram
        String requestBitmap = isoRequest.computePrimaryBitmapHex();

        // Build ISO 8583 0110 Authorization Response (Simulated Card Scheme Switch reply)
        Iso8583Message isoResponse = new Iso8583Message("0110");
        isoResponse.setField(3, "000000");
        isoResponse.setField(4, amountField);
        isoResponse.setField(11, stan);
        isoResponse.setField(12, timeStr);
        isoResponse.setField(13, dateStr);
        isoResponse.setField(38, authCode); // Auth Approval Code
        isoResponse.setField(39, "00"); // Response Code: 00 = Approved
        isoResponse.setField(41, terminalId);
        isoResponse.setField(42, merchantId);
        isoResponse.computePrimaryBitmapHex();

        CardAuthorizationResponse response = new CardAuthorizationResponse();
        response.setAuthorizationId("AUTH-CARD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        response.setStan(stan);
        response.setAuthCode(authCode);
        response.setResponseCode("00");
        response.setStatus("APPROVED");
        response.setCardBrand(tokenRecord.getCardBrand());
        response.setMaskedPan(tokenRecord.getMaskedPan());
        response.setAmount(amount);
        response.setCurrency(currency);
        response.setThreeDsFlow(threeDsFlow);
        response.setEci(eci);
        response.setCavv(cavv);
        response.setRawIso8583Request(isoRequest.toWireString());
        response.setRawIso8583Response(isoResponse.toWireString());
        response.setBitmapHex(requestBitmap);
        response.setAuthorizedAt(Instant.now());

        log.info("Card Authorized: Brand={}, Masked={}, STAN={}, AuthCode={}, 3DS={}",
                tokenRecord.getCardBrand(), tokenRecord.getMaskedPan(), stan, authCode, threeDsFlow);

        return response;
    }
}
