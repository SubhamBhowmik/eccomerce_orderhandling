package com.example.eccomerce_orderhandling.models;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Document(collection = "orders")
public class Order {
    @Id
    private String id;

    @Indexed
    private String userId;

    private String userEmail;
    private String username;
    private List<OrderItem> items;
    private double totalAmount;

    @Indexed
    private String status; // PENDING, PAYMENT_PENDING, CONFIRMED,
    // SHIPPED, DELIVERED, CANCELLED, REFUNDED

    private String shippingAddress;
    private String razorpayOrderId;
    private String transactionId;
    private String idempotencyKey;
    private String trackingId;
    private String cancellationReason;
    private List<OrderTimeline> timeline = new ArrayList<>();

    @Indexed
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt;
    private LocalDateTime paidAt;
}