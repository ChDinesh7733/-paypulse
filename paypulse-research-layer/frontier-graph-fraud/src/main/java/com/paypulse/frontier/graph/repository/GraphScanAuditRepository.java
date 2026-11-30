package com.paypulse.frontier.graph.repository;

import com.paypulse.frontier.graph.entity.GraphScanAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GraphScanAuditRepository extends JpaRepository<GraphScanAuditEntity, String> {
    List<GraphScanAuditEntity> findTop20ByOrderByScannedAtDesc();
    long countByCycleDetected(boolean cycleDetected);
}
