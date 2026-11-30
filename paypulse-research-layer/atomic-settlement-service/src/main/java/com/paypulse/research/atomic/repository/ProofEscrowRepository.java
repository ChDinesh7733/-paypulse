package com.paypulse.research.atomic.repository;

import com.paypulse.research.atomic.model.entity.ProofEscrowEntity;
import com.paypulse.research.atomic.model.enums.EscrowStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProofEscrowRepository extends JpaRepository<ProofEscrowEntity, String> {
    Optional<ProofEscrowEntity> findByIdempotencyKey(String idempotencyKey);
    List<ProofEscrowEntity> findByStatus(EscrowStatus status);
    List<ProofEscrowEntity> findByStatusAndExpiryEpochMsLessThanEqual(EscrowStatus status, Long epochMs);
}
