package com.paypulse.frontier.flowscore.repository;

import com.paypulse.frontier.flowscore.entity.CashFlowTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CashFlowTransactionRepository extends JpaRepository<CashFlowTransactionEntity, String> {
    List<CashFlowTransactionEntity> findByUserIdOrderByTransactionTimeAsc(String userId);
}
