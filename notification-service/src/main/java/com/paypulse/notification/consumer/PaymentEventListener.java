package com.paypulse.notification.consumer;

import com.paypulse.common.events.TransactionEvent;
import com.paypulse.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Kafka event consumer processing asynchronous settlement events from payment-service.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventListener {

    private final NotificationService notificationService;

    @KafkaListener(
            topics = "${paypulse.kafka.topic-payment-events:payment-events}",
            groupId = "${spring.kafka.consumer.group-id:notification-service-group}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onPaymentEvent(@Payload TransactionEvent event) {
        log.info("Received Kafka payment event: type=[{}], txId=[{}], status=[{}]",
                event.eventType(), event.transactionId(), event.status());

        notificationService.processPaymentEvent(event);
    }
}
