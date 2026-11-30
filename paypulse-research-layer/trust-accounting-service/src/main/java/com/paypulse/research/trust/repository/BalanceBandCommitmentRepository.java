package com.paypulse.research.trust.repository;

import com.paypulse.research.trust.model.entity.BalanceBandCommitmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BalanceBandCommitmentRepository extends JpaRepository<BalanceBandCommitmentEntity, String> {

    List<BalanceBandCommitmentEntity> findAllByParticipantId(String participantId);
}
