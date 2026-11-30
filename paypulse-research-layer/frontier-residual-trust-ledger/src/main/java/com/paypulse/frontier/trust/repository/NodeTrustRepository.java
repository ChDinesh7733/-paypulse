package com.paypulse.frontier.trust.repository;

import com.paypulse.frontier.trust.entity.NodeTrustEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NodeTrustRepository extends JpaRepository<NodeTrustEntity, String> {
}
