package com.ecommerce.notificationservice.kafka;

import com.ecommerce.notificationservice.dto.NotificationEvent;
import com.ecommerce.notificationservice.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
/*
 * CHANGED: Acknowledgment import path moved in Spring Kafka 3.x.
 * OLD: org.springframework.kafka.support.Acknowledgment
 * NEW: org.springframework.kafka.support.Acknowledgment  ← same package, but
 *      the underlying mechanism changed; you must NOT call ack.acknowledge()
 *      outside the listener thread in MANUAL_IMMEDIATE mode.
 *
 * Also CHANGED: @Header imports stay the same (Spring Messaging).
 * KafkaHeaders constants are unchanged.
 */
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
        topics = {"order.created", "order.status.updated", "order.cancelled"},
        groupId = "${spring.kafka.consumer.group-id:notification-service-group}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleOrderEvent(
            @Payload Map<String, Object> payload,
            @Header(KafkaHeaders.RECEIVED_TOPIC)        String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION)    int partition,   // CHANGED: RECEIVED_PARTITION_ID → RECEIVED_PARTITION
            @Header(KafkaHeaders.OFFSET)                long offset,
            Acknowledgment acknowledgment) {

        log.info("Received event from topic={} partition={} offset={}", topic, partition, offset);

        try {
            NotificationEvent.OrderEvent event =
                    objectMapper.convertValue(payload, NotificationEvent.OrderEvent.class);

            log.info("Processing eventType={} orderNumber={}", event.getEventType(), event.getOrderNumber());

            switch (event.getEventType()) {
                case "ORDER_CREATED"        -> handleOrderCreated(event);
                case "ORDER_STATUS_UPDATED" -> handleOrderStatusUpdated(event);
                case "ORDER_CANCELLED"      -> handleOrderCancelled(event);
                default -> log.warn("Unhandled event type: {}", event.getEventType());
            }

            // Acknowledge only after successful processing
            acknowledgment.acknowledge();
            log.debug("Event acknowledged for order={}", event.getOrderNumber());

        } catch (Exception e) {
            log.error("Error processing order event from topic={}. Error: {}", topic, e.getMessage(), e);
            // Do NOT acknowledge — Kafka will redeliver based on consumer config
        }
    }

    private void handleOrderCreated(NotificationEvent.OrderEvent event) {
        log.info("Sending order-created notification for order={}", event.getOrderNumber());
        String email  = "customer-" + event.getUserId() + "@example.com";
        String amount = event.getTotalAmount() != null ? event.getTotalAmount().toPlainString() : "0.00";
        emailService.sendEmail(
                emailService.buildOrderCreatedEmail(email, "Customer", event.getOrderNumber(), amount));
    }

    private void handleOrderStatusUpdated(NotificationEvent.OrderEvent event) {
        log.info("Sending status-update notification order={} status={}", event.getOrderNumber(), event.getStatus());
        String email = "customer-" + event.getUserId() + "@example.com";
        emailService.sendEmail(
                emailService.buildOrderStatusEmail(email, "Customer", event.getOrderNumber(), event.getStatus()));
    }

    private void handleOrderCancelled(NotificationEvent.OrderEvent event) {
        log.info("Sending cancellation notification for order={}", event.getOrderNumber());
        String email = "customer-" + event.getUserId() + "@example.com";
        emailService.sendEmail(
                emailService.buildOrderStatusEmail(email, "Customer", event.getOrderNumber(), "CANCELLED"));
    }
}
