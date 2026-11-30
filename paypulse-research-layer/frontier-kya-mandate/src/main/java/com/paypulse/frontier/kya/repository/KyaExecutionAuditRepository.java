package com.paypulse.frontier.kya.repository;

import com.paypulse.frontier.kya.entity.KyaExecutionAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface KyaExecutionAuditRepository extends JpaRepository<KyaExecutionAuditEntity, String> {
    List<KyaExecutionAuditEntity> findTop20ByOrderByEvaluatedAtDesc();
    long countByAuthorized(boolean authorized);
}
