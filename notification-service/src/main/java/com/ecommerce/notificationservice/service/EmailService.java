package com.ecommerce.notificationservice.service;

import com.ecommerce.notificationservice.dto.NotificationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

// CHANGED: javax.mail.* → jakarta.mail.*
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Async
    public void sendEmail(NotificationEvent.EmailPayload payload) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            // CHANGED: MimeMessageHelper constructor signature unchanged,
            // but underlying jakarta.mail types are now used instead of javax.mail
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(payload.getTo());
            helper.setSubject(payload.getSubject());
            helper.setText(payload.getBody(), payload.isHtml());
            mailSender.send(message);
            log.info("Email sent → to={} subject={}", payload.getTo(), payload.getSubject());
        } catch (MessagingException e) {
            log.error("Failed to send email → to={} error={}", payload.getTo(), e.getMessage());
        }
    }

    public NotificationEvent.EmailPayload buildOrderCreatedEmail(
            String email, String firstName, String orderNumber, String totalAmount) {

        String body = """
                <html><body>
                <h2>Hi %s,</h2>
                <p>Your order <strong>%s</strong> has been placed successfully!</p>
                <p>Total: <strong>$%s</strong></p>
                <p>We'll notify you when your order is confirmed.</p>
                <br><p>Thanks for shopping with us!</p>
                </body></html>
                """.formatted(firstName, orderNumber, totalAmount);

        return NotificationEvent.EmailPayload.builder()
                .to(email)
                .subject("Order Confirmation - " + orderNumber)
                .body(body)
                .isHtml(true)
                .build();
    }

    public NotificationEvent.EmailPayload buildOrderStatusEmail(
            String email, String firstName, String orderNumber, String status) {

        // ADDED: Java 21 — switch expression (was a switch statement in 2.7.x version)
        String statusMessage = switch (status) {
            case "CONFIRMED"  -> "Your order has been confirmed and is being prepared.";
            case "PROCESSING" -> "Your order is being processed.";
            case "SHIPPED"    -> "Great news! Your order is on its way.";
            case "DELIVERED"  -> "Your order has been delivered. Enjoy!";
            case "CANCELLED"  -> "Your order has been cancelled. A refund will be processed if applicable.";
            default           -> "Your order status has been updated to: " + status;
        };

        String body = """
                <html><body>
                <h2>Hi %s,</h2>
                <p>Order <strong>%s</strong> update:</p>
                <p>%s</p>
                <br><p>Thank you for shopping with us!</p>
                </body></html>
                """.formatted(firstName, orderNumber, statusMessage);

        return NotificationEvent.EmailPayload.builder()
                .to(email)
                .subject("Order Update - " + orderNumber + " [" + status + "]")
                .body(body)
                .isHtml(true)
                .build();
    }

    public NotificationEvent.EmailPayload buildWelcomeEmail(String email, String firstName) {
        String body = """
                <html><body>
                <h2>Welcome to ECommerce, %s!</h2>
                <p>Your account has been created successfully.</p>
                <p>Start shopping and enjoy great deals!</p>
                <br><p>The ECommerce Team</p>
                </body></html>
                """.formatted(firstName);

        return NotificationEvent.EmailPayload.builder()
                .to(email)
                .subject("Welcome to ECommerce!")
                .body(body)
                .isHtml(true)
                .build();
    }
}
