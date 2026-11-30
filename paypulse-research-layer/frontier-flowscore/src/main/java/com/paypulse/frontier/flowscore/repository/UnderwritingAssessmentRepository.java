package com.paypulse.frontier.flowscore.repository;

import com.paypulse.frontier.flowscore.entity.UnderwritingAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UnderwritingAssessmentRepository extends JpaRepository<UnderwritingAssessmentEntity, String> {
    Optional<UnderwritingAssessmentEntity> findTopByUserIdOrderByAssessedAtDesc(String userId);
    List<UnderwritingAssessmentEntity> findByUserIdOrderByAssessedAtDesc(String userId);
}
