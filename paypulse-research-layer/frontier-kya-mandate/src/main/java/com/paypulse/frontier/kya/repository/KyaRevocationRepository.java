package com.paypulse.frontier.kya.repository;

import com.paypulse.frontier.kya.entity.KyaRevocationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface KyaRevocationRepository extends JpaRepository<KyaRevocationEntity, String> {
    Optional<KyaRevocationEntity> findByMandateId(String mandateId);
    boolean existsByMandateId(String mandateId);
}
