package com.paypulse.payment.repository;

import com.paypulse.payment.entity.SagaStepLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SagaStepLogRepository extends JpaRepository<SagaStepLog, UUID> {

    List<SagaStepLog> findByPaymentIdOrderByTimestampAsc(UUID paymentId);
}
