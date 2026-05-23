package com.example.eccomerce_orderhandling.repository;


import com.example.eccomerce_orderhandling.models.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.Optional;

public interface OrderRepository extends MongoRepository<Order, String> {
    Page<Order> findByUserId(String userId, Pageable pageable);
    Optional<Order> findByRazorpayOrderId(String razorpayOrderId);
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    Page<Order> findAll(Pageable pageable);
}