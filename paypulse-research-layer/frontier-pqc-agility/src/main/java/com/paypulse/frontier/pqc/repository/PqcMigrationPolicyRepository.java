package com.paypulse.frontier.pqc.repository;

import com.paypulse.frontier.pqc.entity.PqcMigrationPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PqcMigrationPolicyRepository extends JpaRepository<PqcMigrationPolicyEntity, String> {
    Optional<PqcMigrationPolicyEntity> findByCorridor(String corridor);
}
