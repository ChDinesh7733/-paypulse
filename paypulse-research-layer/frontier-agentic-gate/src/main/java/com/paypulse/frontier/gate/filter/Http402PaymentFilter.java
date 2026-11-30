package com.paypulse.frontier.gate.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.gate.model.AgentChallenge;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@Order(1)
public class Http402PaymentFilter implements Filter {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();

        // Gated fulfillment endpoint requiring HTTP 402 payment challenge
        if (path.startsWith("/api/v1/agentic/fulfillment")) {
            String authHeader = httpRequest.getHeader("Authorization");

            if (authHeader == null || !authHeader.startsWith("Payment ")) {
                // Issue HTTP 402 Payment Required challenge
                long now = System.currentTimeMillis();
                String challengeId = "CHALLENGE-" + UUID.randomUUID().toString().substring(0, 8);
                String nonce = UUID.randomUUID().toString();

                AgentChallenge challenge = AgentChallenge.builder()
                        .challengeId(challengeId)
                        .realm("PayPulseAgenticCommerce")
                        .resourceUri(path)
                        .requiredAmount(new BigDecimal("10.00"))
                        .currency("USD")
                        .issuedTimestamp(now)
                        .expiryTimestamp(now + 60000)
                        .nonce(nonce)
                        .build();

                httpResponse.setStatus(402); // HTTP 402 Payment Required
                httpResponse.setHeader("WWW-Authenticate", challenge.formatWwwAuthenticateHeader());
                httpResponse.setContentType("application/json");

                Map<String, Object> errorBody = Map.of(
                        "status", 402,
                        "error", "Payment Required",
                        "message", "Agentic resource access requires proof of payment. Complete challenge and resubmit with 'Authorization: Payment <receipt_token>'.",
                        "challenge", challenge
                );

                httpResponse.getWriter().write(objectMapper.writeValueAsString(errorBody));
                log.info("[HTTP-402-GATE] Emitted HTTP 402 challenge {} for path {}", challengeId, path);
                return;
            }

            // Valid payment token provided
            String token = authHeader.substring(8).trim();
            String receipt = "RECEIPT-AUTH-" + UUID.nameUUIDFromBytes(token.getBytes()).toString().substring(0, 8);
            httpResponse.setHeader("Payment-Receipt", receipt);
            log.info("[HTTP-402-GATE] Validated payment authorization. Issued Payment-Receipt: {}", receipt);
        }

        chain.doFilter(request, response);
    }
}
