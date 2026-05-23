package com.example.eccomerce_orderhandling.service;

import com.example.eccomerce_orderhandling.exception.ForbiddenException;
import com.example.eccomerce_orderhandling.exception.OrderNotFoundException;
import com.example.eccomerce_orderhandling.exception.OutOfStockException;
import com.example.eccomerce_orderhandling.models.*;
import com.example.eccomerce_orderhandling.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import org.springframework.data.mongodb.core.query.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartService cartService;
    private final NotificationEventPublisher publisher;
    private final ProductStockService productStockService;


    // Place order from cart
// Place order from cart
    public Order placeOrder(String userId, String userEmail,
                            String username, String shippingAddress,
                            String idempotencyKey, Cart cart) {

        // 1. Check idempotency
        // 1. Check idempotency
        if (idempotencyKey != null) {
            Optional<Order> existing =
                    orderRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                Order existingOrder = existing.get();

                // ✅ Only return if order is still active
                // If cancelled → allow new order with same key
                if (!existingOrder.getStatus().equals("CANCELLED") &&
                        !existingOrder.getStatus().equals("PAYMENT_FAILED")) {
                    log.info("Duplicate order request — returning existing: {}",
                            existingOrder.getId());
                    return existingOrder;
                }

                // Cancelled order → delete old idempotency key and allow retry
                log.info("Previous order was cancelled — allowing retry");
                log.info("existingOrderId: {}",existingOrder.getId());
                orderRepository.delete(existingOrder);
            }
        }

        // 2. Track decremented items for rollback
        List<CartItem> decrementedItems = new ArrayList<>();

        try {
            // 3. Decrement stock for each item
            for (CartItem item : cart.getItems()) {
                productStockService.checkAndDecrementStock(item);
                decrementedItems.add(item); // ← track success
            }

            // 4. Build order items
            List<OrderItem> orderItems = cart.getItems().stream()
                    .map(c -> {
                        OrderItem oi = new OrderItem();
                        oi.setProductId(c.getProductId());
                        oi.setProductName(c.getProductName());
                        oi.setQuantity(c.getQuantity());
                        oi.setPrice(c.getPrice());
                        oi.setTotalPrice(c.getPrice() * c.getQuantity());
                        return oi;
                    }).toList();

            // 5. Create order
            Order order = new Order();
            order.setUserId(userId);
            order.setUserEmail(userEmail);
            order.setUsername(username);
            order.setItems(orderItems);
            order.setTotalAmount(cart.getTotalAmount());
            order.setShippingAddress(shippingAddress);
            order.setStatus("PAYMENT_PENDING");
            order.setIdempotencyKey(idempotencyKey);
            order.getTimeline().add(new OrderTimeline(
                    "PAYMENT_PENDING", "Order created, awaiting payment",
                    LocalDateTime.now(), "SYSTEM"
            ));

            return orderRepository.save(order);

        } catch (Exception e) {
            // ✅ ROLLBACK — restore all decremented stock
            log.error("Order creation failed: {} | Rolling back stock...", e.getMessage());

            for (CartItem item : decrementedItems) {
                productStockService.restoreStock(item);
            }

            log.info("Stock rollback complete for {} items", decrementedItems.size());
            throw new RuntimeException("Order failed: " + e.getMessage());
        }
    }

    // Confirm order after payment
    public Order confirmOrder(String razorpayOrderId, String transactionId) {
        log.info("Finding order by razorpayOrderId: {}", razorpayOrderId);
        Order order = orderRepository
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found"));
        log.info("Order found: {} | status: {}", order.getId(), order.getStatus()); //
        // Idempotent — already confirmed
        if ("CONFIRMED".equals(order.getStatus()))
        {
            log.info("Order already confirmed — skipping"); // ← add
            return order;
        }

        order.setStatus("CONFIRMED");
        order.setTransactionId(transactionId);
        order.setPaidAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        order.getTimeline().add(new OrderTimeline(
                "CONFIRMED", "Payment received successfully",
                LocalDateTime.now(), "SYSTEM"
        ));

        Order saved = orderRepository.save(order);
        log.info("Order saved as CONFIRMED ✅"); // ← add

        // Clear cart
        cartService.clearCart(order.getUserId());
        log.info("Cart cleared ✅");
        // Publish kafka event
        log.info("Publishing Kafka event...");
        publisher.orderPlaced(saved);
        log.info("Kafka event published ✅");

        return saved;
    }

    // Get user's orders
    public Page<Order> getUserOrders(String userId, int page, int size) {
        return orderRepository.findByUserId(userId,
                PageRequest.of(page, size,
                        Sort.by("createdAt").descending()));
    }

    // Get single order — ownership check
    public Order getOrder(String orderId, String userId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found"));

        if (!order.getUserId().equals(userId)) {
            throw new ForbiddenException("Access denied");
        }
        return order;
    }

    // Cancel order
    public Order cancelOrder(String orderId, String userId, String reason) {
        Order order = getOrder(orderId, userId);

        if (List.of("SHIPPED", "DELIVERED").contains(order.getStatus())) {
            throw new RuntimeException("Cannot cancel " + order.getStatus() + " order");
        }

        order.setStatus("CANCELLED");
        order.setCancellationReason(reason);
        order.setUpdatedAt(LocalDateTime.now());
        order.getTimeline().add(new OrderTimeline(
                "CANCELLED", "Order cancelled: " + reason,
                LocalDateTime.now(), userId
        ));

        Order saved = orderRepository.save(order);
        publisher.orderCancelled(saved);
        return saved;
    }

    // Admin — update status
    public Order updateStatus(String orderId, String status,
                              String trackingId, String adminId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found"));

        order.setStatus(status);
        order.setUpdatedAt(LocalDateTime.now());
        if (trackingId != null) order.setTrackingId(trackingId);

        order.getTimeline().add(new OrderTimeline(
                status, "Status updated to " + status,
                LocalDateTime.now(), adminId
        ));

        Order saved = orderRepository.save(order);

        if ("SHIPPED".equals(status))   publisher.orderShipped(saved);
        if ("DELIVERED".equals(status)) publisher.orderDelivered(saved);

        return saved;
    }

    // Admin — get all orders
    public Page<Order> getAllOrders(int page, int size) {
        return null;
    }

    public void cancelOrderOnPaymentFailure(Order order) {
        // 1. Cancel the order
        order.setStatus("CANCELLED");
        order.setCancellationReason("Payment gateway error");
        order.getTimeline().add(new OrderTimeline(
                "CANCELLED", "Cancelled due to payment gateway error",
                LocalDateTime.now(), "SYSTEM"
        ));
        orderRepository.save(order);

        // 2. Restore stock for all items
        order.getItems().forEach(item -> {
            CartItem cartItem = new CartItem();
            cartItem.setProductId(item.getProductId());
            cartItem.setProductName(item.getProductName());
            cartItem.setQuantity(item.getQuantity());
            productStockService.restoreStock(cartItem);
        });

        log.info("Order cancelled + stock restored for order: {}", order.getId());
    }
}