package com.paypulse.frontier.sce.repository;

import com.paypulse.frontier.sce.model.CrossRailStateVector;
import com.paypulse.frontier.sce.model.CrossRailStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CrossRailStateVectorRepository extends JpaRepository<CrossRailStateVector, String> {
    Optional<CrossRailStateVector> findByGtxId(String gtxId);
    List<CrossRailStateVector> findByStatus(CrossRailStatus status);
}
