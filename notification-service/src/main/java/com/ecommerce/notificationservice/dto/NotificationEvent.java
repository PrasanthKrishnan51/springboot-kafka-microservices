package com.ecommerce.notificationservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;


public class NotificationEvent {

    private NotificationEvent() {
    }


    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderEvent {
        private String eventType;
        private String orderId;
        private String orderNumber;
        private String userId;
        private String status;
        private String previousStatus;
        private BigDecimal totalAmount;
        private long timestamp;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserEvent {
        private String eventType;
        private String userId;
        private String username;
        private String email;
        private String firstName;
        private String lastName;
        private long timestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmailPayload {
        private String to;
        private String subject;
        private String body;
        private boolean isHtml;
    }
}
