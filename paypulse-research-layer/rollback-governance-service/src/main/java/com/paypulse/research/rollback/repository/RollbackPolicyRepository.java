package com.paypulse.research.rollback.repository;

import com.paypulse.research.rollback.model.entity.RollbackPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RollbackPolicyRepository extends JpaRepository<RollbackPolicyEntity, String> {

    Optional<RollbackPolicyEntity> findByPolicyIdAndIsActiveTrue(String policyId);
}
