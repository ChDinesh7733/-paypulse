package com.paypulse.frontier.pqc.repository;

import com.paypulse.frontier.pqc.entity.PqcParticipantKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PqcParticipantKeyRepository extends JpaRepository<PqcParticipantKeyEntity, String> {
    Optional<PqcParticipantKeyEntity> findByParticipantIdAndKeyStatus(String participantId, String keyStatus);
}
