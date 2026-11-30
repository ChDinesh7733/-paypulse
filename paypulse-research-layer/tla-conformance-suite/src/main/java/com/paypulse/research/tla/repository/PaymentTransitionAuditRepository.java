package com.paypulse.research.tla.repository;

import com.paypulse.research.tla.model.entity.PaymentTransitionAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentTransitionAuditRepository extends JpaRepository<PaymentTransitionAuditEntity, String> {
    List<PaymentTransitionAuditEntity> findByPaymentIdOrderByTransitionEpochMsAsc(String paymentId);
}
