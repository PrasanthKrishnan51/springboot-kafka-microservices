package com.ecommerce.orderservice.kafka;

import com.ecommerce.orderservice.entity.Order;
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
public class OrderEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.order-created:order.created}")
    private String orderCreatedTopic;

    @Value("${kafka.topics.order-status-updated:order.status.updated}")
    private String orderStatusUpdatedTopic;

    @Value("${kafka.topics.order-cancelled:order.cancelled}")
    private String orderCancelledTopic;

    public void publishOrderCreated(Order order) {
        send(orderCreatedTopic, order.getId(), buildEvent("ORDER_CREATED", order));
    }

    public void publishOrderStatusUpdated(Order order, Order.OrderStatus previousStatus) {
        Map<String, Object> event = buildEvent("ORDER_STATUS_UPDATED", order);
        event.put("previousStatus", previousStatus.name());
        send(orderStatusUpdatedTopic, order.getId(), event);
    }

    public void publishOrderCancelled(Order order) {
        send(orderCancelledTopic, order.getId(), buildEvent("ORDER_CANCELLED", order));
    }

    private Map<String, Object> buildEvent(String eventType, Order order) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType",   eventType);
        event.put("orderId",     order.getId());
        event.put("orderNumber", order.getOrderNumber());
        event.put("userId",      order.getUserId());
        event.put("status",      order.getStatus().name());
        event.put("totalAmount", order.getTotalAmount());
        event.put("timestamp",   System.currentTimeMillis());
        return event;
    }

    private void send(String topic, String key, Object payload) {
        /*
         * CHANGED: Spring Kafka 3.x — ListenableFuture removed.
         * KafkaTemplate.send() returns CompletableFuture<SendResult<K,V>>.
         * Use .whenComplete() instead of .addCallback().
         */
        kafkaTemplate.send(topic, key, payload)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.info("Event sent → topic={} partition={} offset={}",
                                topic,
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    } else {
                        log.error("Failed to send event → topic={} error={}",
                                topic, ex.getMessage(), ex);
                    }
                });
    }
}
