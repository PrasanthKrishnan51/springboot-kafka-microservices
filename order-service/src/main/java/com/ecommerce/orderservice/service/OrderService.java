package com.ecommerce.orderservice.service;

import com.ecommerce.orderservice.dto.OrderDto;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.exception.OrderNotFoundException;
import com.ecommerce.orderservice.exception.OrderStatusException;
import com.ecommerce.orderservice.kafka.OrderEventPublisher;
import com.ecommerce.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderEventPublisher eventPublisher;

    private static final BigDecimal TAX_RATE = new BigDecimal("0.08");
    private static final BigDecimal SHIPPING_COST = new BigDecimal("5.99");
    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("50.00");

    public OrderDto.OrderResponse createOrder(OrderDto.CreateOrderRequest request) {
        List<Order.OrderItem> items = mapToOrderItems(request.getItems());
        BigDecimal subtotal = calculateSubtotal(items);
        BigDecimal tax = subtotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal shipping = subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0
                ? BigDecimal.ZERO : SHIPPING_COST;
        BigDecimal total = subtotal.add(tax).add(shipping);

        Order order = Order.builder()
                .userId(request.getUserId())
                .orderNumber(generateOrderNumber())
                .items(items)
                .subtotal(subtotal)
                .tax(tax)
                .shippingCost(shipping)
                .totalAmount(total)
                .shippingAddress(mapToShippingAddress(request.getShippingAddress()))
                .paymentMethod(request.getPaymentMethod())
                .paymentStatus("PENDING")
                .notes(request.getNotes())
                .status(Order.OrderStatus.PENDING)
                .build();

        Order saved = orderRepository.save(order);
        log.info("Order created: {} for user: {}", saved.getOrderNumber(), saved.getUserId());

        // Publish event to Kafka → Notification Service will consume
        eventPublisher.publishOrderCreated(saved);

        return mapToResponse(saved);
    }

    @Cacheable(value = "orders", key = "#orderId")
    public OrderDto.OrderResponse getOrderById(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + orderId));
        return mapToResponse(order);
    }

    public OrderDto.OrderResponse getOrderByNumber(String orderNumber) {
        Order order = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + orderNumber));
        return mapToResponse(order);
    }

    public Page<OrderDto.OrderResponse> getOrdersByUserId(String userId, Pageable pageable) {
        return orderRepository.findByUserId(userId, pageable).map(this::mapToResponse);
    }

    public Page<OrderDto.OrderResponse> getAllOrders(Pageable pageable) {
        return orderRepository.findAll(pageable).map(this::mapToResponse);
    }

    public Page<OrderDto.OrderResponse> getOrdersByStatus(Order.OrderStatus status, Pageable pageable) {
        return orderRepository.findByStatus(status, pageable).map(this::mapToResponse);
    }

    @CacheEvict(value = "orders", key = "#orderId")
    public OrderDto.OrderResponse updateOrderStatus(String orderId,
                                                    OrderDto.UpdateOrderStatusRequest request) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + orderId));

        validateStatusTransition(order.getStatus(), request.getStatus());

        Order.OrderStatus previousStatus = order.getStatus();
        order.setStatus(request.getStatus());

        // Set timestamp based on new status
        LocalDateTime now = LocalDateTime.now();
        switch (request.getStatus()) {
            case CONFIRMED   -> order.setConfirmedAt(now);
            case SHIPPED     -> order.setShippedAt(now);
            case DELIVERED   -> order.setDeliveredAt(now);
            case CANCELLED   -> order.setCancelledAt(now);
            default          -> { /* no timestamp update needed */ }
        }

        if (request.getNotes() != null) {
            order.setNotes(request.getNotes());
        }

        Order updated = orderRepository.save(order);
        log.info("Order {} status updated: {} → {}", order.getOrderNumber(),
                previousStatus, updated.getStatus());

        // Notify via Kafka
        if (request.getStatus() == Order.OrderStatus.CANCELLED) {
            eventPublisher.publishOrderCancelled(updated);
        } else {
            eventPublisher.publishOrderStatusUpdated(updated, previousStatus);
        }

        return mapToResponse(updated);
    }

    @CacheEvict(value = "orders", key = "#orderId")
    public void cancelOrder(String orderId, String userId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + orderId));

        if (!order.getUserId().equals(userId)) {
            throw new SecurityException("You are not authorized to cancel this order");
        }

        if (!List.of(Order.OrderStatus.PENDING, Order.OrderStatus.CONFIRMED)
                .contains(order.getStatus())) {
            throw new OrderStatusException("Cannot cancel order in status: " + order.getStatus());
        }

        Order.OrderStatus previousStatus = order.getStatus();
        order.setStatus(Order.OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());

        Order saved = orderRepository.save(order);
        eventPublisher.publishOrderCancelled(saved);
        log.info("Order {} cancelled by user: {}", order.getOrderNumber(), userId);
    }

    // ──────────── Private helpers ────────────

    private String generateOrderNumber() {
        return "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private BigDecimal calculateSubtotal(List<Order.OrderItem> items) {
        return items.stream()
                .map(Order.OrderItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Order.OrderItem> mapToOrderItems(List<OrderDto.OrderItemRequest> requests) {
        return requests.stream().map(req -> {
            BigDecimal total = req.getUnitPrice()
                    .multiply(BigDecimal.valueOf(req.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            return Order.OrderItem.builder()
                    .productId(req.getProductId())
                    .productName(req.getProductName())
                    .sku(req.getSku())
                    .quantity(req.getQuantity())
                    .unitPrice(req.getUnitPrice())
                    .totalPrice(total)
                    .build();
        }).collect(Collectors.toList());
    }

    private Order.ShippingAddress mapToShippingAddress(OrderDto.ShippingAddressRequest req) {
        return Order.ShippingAddress.builder()
                .fullName(req.getFullName())
                .addressLine1(req.getAddressLine1())
                .addressLine2(req.getAddressLine2())
                .city(req.getCity())
                .state(req.getState())
                .zipCode(req.getZipCode())
                .country(req.getCountry())
                .phone(req.getPhone())
                .build();
    }

    private void validateStatusTransition(Order.OrderStatus current, Order.OrderStatus next) {
        boolean valid = switch (current) {
            case PENDING    -> List.of(Order.OrderStatus.CONFIRMED, Order.OrderStatus.CANCELLED).contains(next);
            case CONFIRMED  -> List.of(Order.OrderStatus.PROCESSING, Order.OrderStatus.CANCELLED).contains(next);
            case PROCESSING -> next == Order.OrderStatus.SHIPPED;
            case SHIPPED    -> next == Order.OrderStatus.DELIVERED;
            default         -> false;
        };
        if (!valid) {
            throw new OrderStatusException(
                    String.format("Invalid status transition: %s → %s", current, next));
        }
    }

    private OrderDto.OrderResponse mapToResponse(Order order) {
        return OrderDto.OrderResponse.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .userId(order.getUserId())
                .status(order.getStatus())
                .items(order.getItems())
                .subtotal(order.getSubtotal())
                .tax(order.getTax())
                .shippingCost(order.getShippingCost())
                .totalAmount(order.getTotalAmount())
                .shippingAddress(order.getShippingAddress())
                .paymentMethod(order.getPaymentMethod())
                .paymentStatus(order.getPaymentStatus())
                .notes(order.getNotes())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .confirmedAt(order.getConfirmedAt())
                .shippedAt(order.getShippedAt())
                .deliveredAt(order.getDeliveredAt())
                .cancelledAt(order.getCancelledAt())
                .build();
    }
}
