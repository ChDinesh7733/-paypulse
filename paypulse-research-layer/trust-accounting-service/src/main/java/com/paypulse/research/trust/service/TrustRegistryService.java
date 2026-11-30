package com.paypulse.research.trust.service;

import com.paypulse.research.trust.exception.PropertyNotFoundException;
import com.paypulse.research.trust.model.dto.TrustAuditReportDto;
import com.paypulse.research.trust.model.dto.TrustPropertyDto;
import com.paypulse.research.trust.model.entity.TrustPropertyEntity;
import com.paypulse.research.trust.model.enums.AuditStatus;
import com.paypulse.research.trust.model.enums.RiskBearer;
import com.paypulse.research.trust.model.enums.TrustCategory;
import com.paypulse.research.trust.model.enums.VerificationType;
import com.paypulse.research.trust.repository.TrustPropertyRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrustRegistryService {

    private static final Logger log = LoggerFactory.getLogger(TrustRegistryService.class);
    private final TrustPropertyRepository propertyRepository;

    @Transactional(readOnly = true)
    public List<TrustPropertyDto> getProperties(VerificationType verificationType, RiskBearer riskBearer, TrustCategory category) {
        List<TrustPropertyEntity> entities;
        if (verificationType != null) {
            entities = propertyRepository.findAllByVerificationType(verificationType);
        } else if (riskBearer != null) {
            entities = propertyRepository.findAllByRiskBearer(riskBearer);
        } else if (category != null) {
            entities = propertyRepository.findAllByCategory(category);
        } else {
            entities = propertyRepository.findAll();
        }

        long now = Instant.now().toEpochMilli();
        return entities.stream().map(e -> toDto(e, now)).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TrustPropertyDto getPropertyById(String propertyId) {
        long now = Instant.now().toEpochMilli();
        return propertyRepository.findById(propertyId)
                .map(e -> toDto(e, now))
                .orElseThrow(() -> new PropertyNotFoundException(propertyId));
    }

    @Transactional
    public TrustPropertyDto registerOrUpdateProperty(TrustPropertyDto dto) {
        long now = Instant.now().toEpochMilli();
        AuditStatus status = dto.getAuditStatus();
        if (status == null) {
            status = dto.getReviewExpiryEpochMs() != null && dto.getReviewExpiryEpochMs() < now
                    ? AuditStatus.REVIEW_OVERDUE
                    : AuditStatus.ACTIVE_VALIDATED;
        }

        TrustPropertyEntity entity = TrustPropertyEntity.builder()
                .propertyId(dto.getPropertyId())
                .name(dto.getName())
                .category(dto.getCategory())
                .verificationType(dto.getVerificationType())
                .cryptographicPrimitive(dto.getCryptographicPrimitive())
                .assumptionDescription(dto.getAssumptionDescription())
                .riskBearer(dto.getRiskBearer())
                .exposureBoundUsd(dto.getExposureBoundUsd())
                .reviewExpiryEpochMs(dto.getReviewExpiryEpochMs())
                .auditStatus(status)
                .build();

        TrustPropertyEntity saved = propertyRepository.save(entity);
        log.info("[TRUST_PROPERTY_RECORDED] ID: {}, Type: {}, Exposure: ${}",
                saved.getPropertyId(), saved.getVerificationType(), saved.getExposureBoundUsd());
        return toDto(saved, now);
    }

    @Transactional(readOnly = true)
    public TrustAuditReportDto generateAuditReport() {
        long now = Instant.now().toEpochMilli();
        List<TrustPropertyEntity> all = propertyRepository.findAll();

        int total = all.size();
        int provenCount = (int) all.stream().filter(p -> p.getVerificationType() == VerificationType.PROVEN).count();
        int trustedCount = total - provenCount;

        double coveragePercent = total > 0
                ? Math.round(((double) provenCount / total) * 10000.0) / 100.0
                : 0.0;

        BigDecimal totalTrustedExposure = all.stream()
                .filter(p -> p.getVerificationType() == VerificationType.TRUSTED)
                .map(TrustPropertyEntity::getExposureBoundUsd)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> exposureByBearer = new HashMap<>();
        for (TrustPropertyEntity p : all) {
            if (p.getVerificationType() == VerificationType.TRUSTED) {
                String bearer = p.getRiskBearer().name();
                exposureByBearer.put(bearer,
                        exposureByBearer.getOrDefault(bearer, BigDecimal.ZERO).add(p.getExposureBoundUsd()));
            }
        }

        List<TrustPropertyDto> overdue = all.stream()
                .filter(p -> p.getReviewExpiryEpochMs() < now)
                .map(e -> toDto(e, now))
                .collect(Collectors.toList());

        String tier = coveragePercent >= 35.0
                ? "AAA - QUANTITATIVE RESIDUAL TRUST ACCOUNTED"
                : "BBB - HIGH RESIDUAL TRUST EXPOSURE";

        return TrustAuditReportDto.builder()
                .totalPropertiesCount(total)
                .provenPropertiesCount(provenCount)
                .trustedPropertiesCount(trustedCount)
                .cryptographicProofCoveragePercent(coveragePercent)
                .totalTrustedExposureUsd(totalTrustedExposure.setScale(2, RoundingMode.HALF_UP))
                .exposureByRiskBearerUsd(exposureByBearer)
                .overdueReviewProperties(overdue)
                .auditTimestamp(Instant.now().toString())
                .auditAssessmentTier(tier)
                .build();
    }

    private TrustPropertyDto toDto(TrustPropertyEntity entity, long now) {
        AuditStatus currentStatus = entity.getAuditStatus();
        if (entity.getReviewExpiryEpochMs() != null && entity.getReviewExpiryEpochMs() < now) {
            currentStatus = AuditStatus.REVIEW_OVERDUE;
        }

        return TrustPropertyDto.builder()
                .propertyId(entity.getPropertyId())
                .name(entity.getName())
                .category(entity.getCategory())
                .verificationType(entity.getVerificationType())
                .cryptographicPrimitive(entity.getCryptographicPrimitive())
                .assumptionDescription(entity.getAssumptionDescription())
                .riskBearer(entity.getRiskBearer())
                .exposureBoundUsd(entity.getExposureBoundUsd())
                .reviewExpiryEpochMs(entity.getReviewExpiryEpochMs())
                .auditStatus(currentStatus)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
