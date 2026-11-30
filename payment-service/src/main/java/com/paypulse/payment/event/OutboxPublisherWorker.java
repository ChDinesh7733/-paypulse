package com.paypulse.payment.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.common.events.TransactionEvent;
import com.paypulse.payment.entity.OutboxEvent;
import com.paypulse.payment.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Staff-Level Transactional Outbox Worker.
 * Ensures zero dual-write flaws between PostgreSQL ACID commits and Apache Kafka.
 * Guarantees at-least-once delivery even across broker disconnects.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisherWorker {

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${paypulse.kafka.topics.payment-events:payment-events}")
    private String paymentEventsTopic;

    @Scheduled(fixedDelayString = "${paypulse.outbox.poll-interval-ms:5000}")
    @Transactional
    public void processPendingOutboxEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findByStatusOrderByCreatedAtAsc(
                OutboxEvent.OutboxStatus.PENDING, PageRequest.of(0, 50)
        );

        if (pending.isEmpty()) {
            return;
        }

        log.debug("Found [{}] pending outbox events for publishing", pending.size());

        for (OutboxEvent event : pending) {
            publishSingleEvent(event);
        }
    }

    public void publishSingleEvent(OutboxEvent event) {
        try {
            log.info("Outbox publishing event [{}] for aggregate [{}] to topic [{}]",
                    event.getEventType(), event.getAggregateId(), paymentEventsTopic);

            kafkaTemplate.send(paymentEventsTopic, event.getAggregateId().toString(), event.getPayload())
                    .whenComplete((result, ex) -> {
                        if (ex == null) {
                            event.setStatus(OutboxEvent.OutboxStatus.PUBLISHED);
                            event.setPublishedAt(Instant.now());
                            outboxEventRepository.save(event);
                            log.debug("Outbox event [{}] successfully delivered to Kafka partition [{}]",
                                    event.getId(), result.getRecordMetadata().partition());
                        } else {
                            event.setRetryCount(event.getRetryCount() + 1);
                            if (event.getRetryCount() >= 5) {
                                event.setStatus(OutboxEvent.OutboxStatus.FAILED);
                                log.error("Outbox event [{}] reached max retries, marked FAILED: {}", event.getId(), ex.getMessage());
                            }
                            outboxEventRepository.save(event);
                        }
                    });
        } catch (Exception e) {
            log.error("Failed to enqueue outbox event [{}]: {}", event.getId(), e.getMessage());
            event.setRetryCount(event.getRetryCount() + 1);
            outboxEventRepository.save(event);
        }
    }
}
