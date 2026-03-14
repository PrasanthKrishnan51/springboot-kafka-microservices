package com.ecommerce.notificationservice.kafka;

import com.ecommerce.notificationservice.dto.NotificationEvent;
import com.ecommerce.notificationservice.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventConsumer {

    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
        topics = {"user.registered", "user.updated"},
        groupId = "${spring.kafka.consumer.group-id:notification-service-group}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleUserEvent(
            @Payload Map<String, Object> payload,
            @Header(KafkaHeaders.RECEIVED_TOPIC)     String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,   // CHANGED: RECEIVED_PARTITION_ID → RECEIVED_PARTITION
            @Header(KafkaHeaders.OFFSET)             long offset,
            Acknowledgment acknowledgment) {

        log.info("Received user event from topic={} partition={} offset={}", topic, partition, offset);

        try {
            NotificationEvent.UserEvent event =
                    objectMapper.convertValue(payload, NotificationEvent.UserEvent.class);

            log.info("Processing user event={} userId={}", event.getEventType(), event.getUserId());

            switch (event.getEventType()) {
                case "USER_REGISTERED" -> handleUserRegistered(event);
                case "USER_UPDATED"    -> log.info("User updated: {}", event.getUsername());
                default                -> log.warn("Unhandled user event type: {}", event.getEventType());
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing user event from topic={}. Error: {}", topic, e.getMessage(), e);
        }
    }

    private void handleUserRegistered(NotificationEvent.UserEvent event) {
        log.info("Sending welcome email to: {}", event.getEmail());
        emailService.sendEmail(
                emailService.buildWelcomeEmail(event.getEmail(), event.getFirstName()));
    }
}
