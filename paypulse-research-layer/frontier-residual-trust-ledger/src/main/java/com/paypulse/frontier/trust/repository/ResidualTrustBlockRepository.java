package com.paypulse.frontier.trust.repository;

import com.paypulse.frontier.trust.entity.ResidualTrustBlockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResidualTrustBlockRepository extends JpaRepository<ResidualTrustBlockEntity, Long> {
    Optional<ResidualTrustBlockEntity> findByBlockHash(String blockHash);
    Optional<ResidualTrustBlockEntity> findTopByOrderByHeightDesc();
}
