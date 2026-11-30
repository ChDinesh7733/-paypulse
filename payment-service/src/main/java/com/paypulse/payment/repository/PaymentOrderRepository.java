package com.paypulse.payment.repository;

import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.payment.entity.PaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, UUID> {

    Optional<PaymentOrder> findByIdempotencyKey(String idempotencyKey);

    List<PaymentOrder> findByStatus(PaymentStatus status);

    long countBySourceWalletIdAndCreatedAtAfter(UUID sourceWalletId, java.time.Instant createdAt);
}
