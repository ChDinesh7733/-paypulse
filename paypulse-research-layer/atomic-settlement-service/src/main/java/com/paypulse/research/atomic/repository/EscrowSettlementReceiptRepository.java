package com.paypulse.research.atomic.repository;

import com.paypulse.research.atomic.model.entity.EscrowSettlementReceiptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EscrowSettlementReceiptRepository extends JpaRepository<EscrowSettlementReceiptEntity, String> {
    Optional<EscrowSettlementReceiptEntity> findByEscrowId(String escrowId);
    List<EscrowSettlementReceiptEntity> findByRecipientAccount(String account);
}
