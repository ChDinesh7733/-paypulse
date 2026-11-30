package com.paypulse.research.trust.repository;

import com.paypulse.research.trust.model.entity.SpendingAuthorityKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SpendingAuthorityKeyRepository extends JpaRepository<SpendingAuthorityKeyEntity, String> {

    Optional<SpendingAuthorityKeyEntity> findByAuthorityIdAndIsRevokedFalse(String authorityId);
}
