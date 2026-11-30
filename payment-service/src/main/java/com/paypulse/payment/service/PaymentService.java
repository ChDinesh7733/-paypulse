package com.paypulse.payment.service;

import com.paypulse.common.dto.PaymentInitiateRequest;
import com.paypulse.common.dto.PaymentInitiateResponse;

import java.util.UUID;

public interface PaymentService {

    PaymentInitiateResponse initiatePayment(String idempotencyKey, PaymentInitiateRequest request);

    PaymentInitiateResponse getPayment(UUID paymentId);

    PaymentInitiateResponse getPaymentByIdempotencyKey(String idempotencyKey);
}
