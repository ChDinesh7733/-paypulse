package com.paypulse.research.rollback.repository;

import com.paypulse.research.rollback.model.entity.SagaCompensationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SagaCompensationRepository extends JpaRepository<SagaCompensationEntity, String> {

    Optional<SagaCompensationEntity> findByRollbackRequestId(String rollbackRequestId);
}
