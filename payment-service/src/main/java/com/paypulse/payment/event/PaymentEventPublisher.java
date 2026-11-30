package com.paypulse.payment.event;

import com.paypulse.common.events.TransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Publishes transactional settlement events to Apache Kafka 'payment-events' topic.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventPublisher {

    private final KafkaTemplate<String, TransactionEvent> kafkaTemplate;

    @Value("${paypulse.kafka.topic-payment-events:payment-events}")
    private String paymentEventsTopic;

    public void publish(TransactionEvent event) {
        String key = event.transactionId().toString();
        log.info("Streaming event [{}] for txId [{}] to Kafka topic [{}]",
                event.eventType(), key, paymentEventsTopic);

        CompletableFuture<SendResult<String, TransactionEvent>> future =
                kafkaTemplate.send(paymentEventsTopic, key, event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish event [{}] for txId [{}]: {}",
                        event.eventType(), key, ex.getMessage(), ex);
            } else {
                log.info("Successfully delivered event [{}] to partition [{}] at offset [{}]",
                        event.eventType(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }
}
