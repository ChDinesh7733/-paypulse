package com.paypulse.frontier.tla.repository;

import com.paypulse.frontier.tla.entity.FormalHoldEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FormalHoldRepository extends JpaRepository<FormalHoldEntity, String> {
    List<FormalHoldEntity> findByAccountIdOrderByCreatedAtDesc(String accountId);
}
