package com.example.eccomerce_orderhandling.controller;


import com.example.eccomerce_orderhandling.models.Cart;
import com.example.eccomerce_orderhandling.models.Order;
import com.example.eccomerce_orderhandling.service.CartService;
import com.example.eccomerce_orderhandling.service.OrderService;
import com.example.eccomerce_orderhandling.service.PaymentService;
import com.razorpay.RazorpayException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    private final OrderService orderService;
    private final CartService cartService;
    private final PaymentService paymentService;

    // Place order
    @PostMapping("/place")
    public ResponseEntity<?> placeOrder(
            @RequestBody Map<String, String> body,
            @RequestHeader("Authorization") String authToken) // ← capture token
            throws Exception {
        Authentication auth = getAuth();
        String userId = (String) auth.getCredentials();
        String userEmail = (String) auth.getPrincipal();

        Cart cart = cartService.getCart(userId);
        if (cart.getItems().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Cart is empty"));
        }

        Order order = null;
        try {
            // 1. Create order (decrements stock)
            order = orderService.placeOrder(
                    userId, userEmail,
                    body.get("username"),
                    body.get("shippingAddress"),
                    body.get("idempotencyKey"),
                    cart
            );

            // 2. Create Razorpay payment order
            Map<String, Object> paymentData =
                    paymentService.createPaymentOrder(order);

            return ResponseEntity.ok(paymentData);

        } catch (RazorpayException e) {
            // ✅ Razorpay failed → cancel order + restore stock
            log.error("Razorpay failed: {}", e.getMessage());

            if (order != null) {
                orderService.cancelOrderOnPaymentFailure(order);
            }

            return ResponseEntity.status(500)
                    .body(Map.of(
                            "error", "PAYMENT_GATEWAY_ERROR",
                            "message", "Payment setup failed. Please try again."
                    ));
        }
    }

    // Get my orders
    @GetMapping
    public ResponseEntity<?> getMyOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        String userId = (String) getAuth().getCredentials();
        return ResponseEntity.ok(
                orderService.getUserOrders(userId, page, size));
    }

    // Get single order
    @GetMapping("/{orderId}")
    public ResponseEntity<?> getOrder(@PathVariable String orderId) {
        String userId = (String) getAuth().getCredentials();
        return ResponseEntity.ok(orderService.getOrder(orderId, userId));
    }

    // Cancel order
    @PutMapping("/{orderId}/cancel")
    public ResponseEntity<?> cancelOrder(
            @PathVariable String orderId,
            @RequestBody Map<String, String> body) {
        String userId = (String) getAuth().getCredentials();
        return ResponseEntity.ok(
                orderService.cancelOrder(orderId, userId, body.get("reason")));
    }

    // Admin — get all orders
    @GetMapping("/admin/all")
    public ResponseEntity<?> getAllOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(orderService.getAllOrders(page, size));
    }

    // Admin — update status
    @PutMapping("/admin/{orderId}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String orderId,
            @RequestBody Map<String, String> body) {
        String adminId = (String) getAuth().getCredentials();
        return ResponseEntity.ok(orderService.updateStatus(
                orderId,
                body.get("status"),
                body.get("trackingId"),
                adminId
        ));
    }

    private Authentication getAuth() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
