package com.paypulse.frontier.tla.repository;

import com.paypulse.frontier.tla.entity.HoldTransitionAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HoldTransitionAuditRepository extends JpaRepository<HoldTransitionAuditEntity, String> {
    List<HoldTransitionAuditEntity> findByHoldIdOrderByTransitionedAtAsc(String holdId);
}
