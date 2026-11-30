package com.paypulse.frontier.tla.repository;

import com.paypulse.frontier.tla.entity.HoldCaptureEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HoldCaptureRepository extends JpaRepository<HoldCaptureEntity, String> {
    List<HoldCaptureEntity> findByHoldIdOrderByCapturedAtAsc(String holdId);
}
