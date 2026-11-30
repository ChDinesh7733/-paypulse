package com.paypulse.frontier.graph.repository;

import com.paypulse.frontier.graph.entity.FraudRingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudRingRepository extends JpaRepository<FraudRingEntity, String> {
    List<FraudRingEntity> findTop20ByOrderByDetectedAtDesc();
    long countBySeverity(String severity);
}
