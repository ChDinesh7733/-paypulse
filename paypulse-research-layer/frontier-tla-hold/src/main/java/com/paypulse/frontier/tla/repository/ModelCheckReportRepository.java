package com.paypulse.frontier.tla.repository;

import com.paypulse.frontier.tla.entity.ModelCheckReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ModelCheckReportRepository extends JpaRepository<ModelCheckReportEntity, String> {
    List<ModelCheckReportEntity> findAllByOrderByEvaluatedAtDesc();
}
