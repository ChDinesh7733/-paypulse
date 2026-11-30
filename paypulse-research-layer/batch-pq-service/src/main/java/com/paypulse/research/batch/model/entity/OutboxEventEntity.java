package com.paypulse.research.batch.model.entity;

import com.paypulse.research.batch.model.enums.OutboxStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "pq_outbox_events")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEventEntity {

    @Id
    @Column(name = "outbox_id", length = 64, nullable = false)
    private String outboxId;

    @Column(name = "aggregate_id", length = 64, nullable = false)
    private String aggregateId;

    @Column(name = "event_type", length = 64, nullable = false)
    private String eventType;

    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private OutboxStatus status;

    @Column(name = "created_epoch_ms", nullable = false)
    private Long createdEpochMs;

    @Column(name = "processed_epoch_ms")
    private Long processedEpochMs;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
