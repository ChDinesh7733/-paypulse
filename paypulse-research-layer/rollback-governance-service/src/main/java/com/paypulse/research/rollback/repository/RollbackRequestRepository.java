package com.paypulse.research.rollback.repository;

import com.paypulse.research.rollback.model.entity.RollbackRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RollbackRequestRepository extends JpaRepository<RollbackRequestEntity, String> {

    Optional<RollbackRequestEntity> findByIdempotencyKey(String idempotencyKey);
}
