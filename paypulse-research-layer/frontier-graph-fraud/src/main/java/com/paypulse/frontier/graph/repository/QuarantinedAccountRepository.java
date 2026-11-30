package com.paypulse.frontier.graph.repository;

import com.paypulse.frontier.graph.entity.QuarantinedAccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuarantinedAccountRepository extends JpaRepository<QuarantinedAccountEntity, String> {
    List<QuarantinedAccountEntity> findByStatus(String status);
    boolean existsByAccountIdAndStatus(String accountId, String status);
}
