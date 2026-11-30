package com.paypulse.frontier.flowscore.repository;

import com.paypulse.frontier.flowscore.entity.FlowScoreProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface FlowScoreProfileRepository extends JpaRepository<FlowScoreProfileEntity, String> {
    Optional<FlowScoreProfileEntity> findByUserId(String userId);
}
