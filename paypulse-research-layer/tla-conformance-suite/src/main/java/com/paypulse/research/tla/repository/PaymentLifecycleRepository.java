package com.paypulse.research.tla.repository;

import com.paypulse.research.tla.model.entity.PaymentLifecycleEntity;
import com.paypulse.research.tla.model.enums.PaymentState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentLifecycleRepository extends JpaRepository<PaymentLifecycleEntity, String> {
    Optional<PaymentLifecycleEntity> findByIdempotencyKey(String idempotencyKey);
    List<PaymentLifecycleEntity> findByState(PaymentState state);
}
