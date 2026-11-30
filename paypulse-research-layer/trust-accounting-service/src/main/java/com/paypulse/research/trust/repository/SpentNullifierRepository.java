package com.paypulse.research.trust.repository;

import com.paypulse.research.trust.model.entity.SpentNullifierEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SpentNullifierRepository extends JpaRepository<SpentNullifierEntity, String> {

    boolean existsByNullifierHash(String nullifierHash);

    Optional<SpentNullifierEntity> findByNullifierHash(String nullifierHash);
}
