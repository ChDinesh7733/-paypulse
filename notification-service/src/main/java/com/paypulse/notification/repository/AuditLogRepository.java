package com.paypulse.notification.repository;

import com.paypulse.common.enums.EventType;
import com.paypulse.notification.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    List<AuditLog> findByTransactionIdOrderByRecordedAtDesc(UUID transactionId);

    List<AuditLog> findByEventTypeOrderByRecordedAtDesc(EventType eventType);
}
