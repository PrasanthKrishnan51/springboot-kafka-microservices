package com.ecommerce.userservice.kafka;

import com.ecommerce.userservice.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.user-registered:user.registered}")
    private String userRegisteredTopic;

    @Value("${kafka.topics.user-updated:user.updated}")
    private String userUpdatedTopic;

    public void publishUserRegistered(User user) {
        Map<String, Object> event = buildEvent("USER_REGISTERED", user);
        send(userRegisteredTopic, user.getId(), event);
    }

    public void publishUserUpdated(User user) {
        Map<String, Object> event = buildEvent("USER_UPDATED", user);
        send(userUpdatedTopic, user.getId(), event);
    }

    private Map<String, Object> buildEvent(String eventType, User user) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType",  eventType);
        event.put("userId",     user.getId());
        event.put("username",   user.getUsername());
        event.put("email",      user.getEmail());
        event.put("firstName",  user.getFirstName());
        event.put("lastName",   user.getLastName());
        event.put("timestamp",  System.currentTimeMillis());
        return event;
    }

    private void send(String topic, String key, Object payload) {
        /*
         * CHANGED: Spring Kafka 3.x removed ListenableFuture.
         * KafkaTemplate.send() now returns CompletableFuture<SendResult<K,V>>.
         *
         * OLD (2.x):
         *   kafkaTemplate.send(...).addCallback(
         *       new ListenableFutureCallback<SendResult<>>() {
         *           onSuccess / onFailure
         *       });
         *
         * NEW (3.x):
         *   kafkaTemplate.send(...).whenComplete((result, ex) -> { ... });
         */
        kafkaTemplate.send(topic, key, payload)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.info("Event sent to topic={} partition={} offset={}",
                                topic,
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    } else {
                        log.error("Failed to send event to topic={}. Error: {}",
                                topic, ex.getMessage(), ex);
                    }
                });
    }
}
