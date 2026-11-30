package com.paypulse.notification.repository;

import com.paypulse.notification.entity.ReceiptRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReceiptRecordRepository extends JpaRepository<ReceiptRecord, UUID> {

    Optional<ReceiptRecord> findByTransactionId(UUID transactionId);
}
