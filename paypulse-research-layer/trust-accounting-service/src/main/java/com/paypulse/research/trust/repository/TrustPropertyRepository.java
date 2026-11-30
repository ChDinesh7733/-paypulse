package com.paypulse.research.trust.repository;

import com.paypulse.research.trust.model.entity.TrustPropertyEntity;
import com.paypulse.research.trust.model.enums.RiskBearer;
import com.paypulse.research.trust.model.enums.TrustCategory;
import com.paypulse.research.trust.model.enums.VerificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustPropertyRepository extends JpaRepository<TrustPropertyEntity, String> {

    List<TrustPropertyEntity> findAllByVerificationType(VerificationType verificationType);

    List<TrustPropertyEntity> findAllByRiskBearer(RiskBearer riskBearer);

    List<TrustPropertyEntity> findAllByCategory(TrustCategory category);

    List<TrustPropertyEntity> findAllByReviewExpiryEpochMsLessThan(Long nowEpochMs);
}
