package com.paypulse.research.batch.repository;

import com.paypulse.research.batch.model.entity.BatchedPaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BatchedPaymentRepository extends JpaRepository<BatchedPaymentEntity, String> {

    List<BatchedPaymentEntity> findByBatchIdOrderByLeafIndexAsc(String batchId);

    Optional<BatchedPaymentEntity> findByPaymentId(String paymentId);
}
