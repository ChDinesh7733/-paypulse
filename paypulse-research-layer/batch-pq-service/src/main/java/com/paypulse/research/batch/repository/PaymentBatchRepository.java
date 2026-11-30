package com.paypulse.research.batch.repository;

import com.paypulse.research.batch.model.entity.PaymentBatchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentBatchRepository extends JpaRepository<PaymentBatchEntity, String> {

    Optional<PaymentBatchEntity> findTopByOrderByBatchSeqDesc();

    List<PaymentBatchEntity> findTop10ByOrderByCreatedEpochMsDesc();

    @Query("SELECT COALESCE(SUM(b.paymentCount), 0) FROM PaymentBatchEntity b")
    Long sumTotalPayments();

    @Query("SELECT COALESCE(SUM(b.totalVolumeUsd), 0) FROM PaymentBatchEntity b")
    BigDecimal sumTotalVolumeUsd();
}
