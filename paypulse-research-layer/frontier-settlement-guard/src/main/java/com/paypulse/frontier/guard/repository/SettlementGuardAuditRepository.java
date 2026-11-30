package com.paypulse.frontier.guard.repository;

import com.paypulse.frontier.guard.entity.SettlementGuardAuditLogEntity;
import com.paypulse.frontier.guard.model.ProofStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SettlementGuardAuditRepository extends JpaRepository<SettlementGuardAuditLogEntity, UUID> {
    Optional<SettlementGuardAuditLogEntity> findByTransactionId(String transactionId);
    Page<SettlementGuardAuditLogEntity> findByProofStatus(ProofStatus proofStatus, Pageable pageable);
    long countByProofStatus(ProofStatus proofStatus);
}
