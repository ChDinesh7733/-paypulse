package com.paypulse.frontier.trust.repository;

import com.paypulse.frontier.trust.entity.ByzantineIncidentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ByzantineIncidentRepository extends JpaRepository<ByzantineIncidentEntity, String> {
    List<ByzantineIncidentEntity> findByNodeIdOrderByOccurredAtDesc(String nodeId);
    List<ByzantineIncidentEntity> findTop20ByOrderByOccurredAtDesc();
}
