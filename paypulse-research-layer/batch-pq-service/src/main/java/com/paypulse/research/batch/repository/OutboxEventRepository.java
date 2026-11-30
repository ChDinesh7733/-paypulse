package com.paypulse.research.batch.repository;

import com.paypulse.research.batch.model.entity.OutboxEventEntity;
import com.paypulse.research.batch.model.enums.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, String> {

    List<OutboxEventEntity> findByStatus(OutboxStatus status);

    List<OutboxEventEntity> findByAggregateId(String aggregateId);
}
