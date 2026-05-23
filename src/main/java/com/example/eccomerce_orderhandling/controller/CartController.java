package com.example.eccomerce_orderhandling.controller;

import com.example.eccomerce_orderhandling.models.CartItem;
import com.example.eccomerce_orderhandling.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ResponseEntity<?> getCart() {
        String userId = getUserId();
        return ResponseEntity.ok(cartService.getCart(userId));
    }

    @PostMapping("/add")
    public ResponseEntity<?> addItem(@RequestBody CartItem item) {
        String userId = getUserId();
        return ResponseEntity.ok(cartService.addItem(userId, item));
    }

    @PutMapping("/update")
    public ResponseEntity<?> updateItem(@RequestBody Map<String, Object> body) {
        String userId = getUserId();
        String productId = (String) body.get("productId");
        int quantity = (int) body.get("quantity");
        return ResponseEntity.ok(cartService.updateItem(userId, productId, quantity));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<?> clearCart() {
        cartService.clearCart(getUserId());
        return ResponseEntity.ok(Map.of("message", "Cart cleared"));
    }

    private String getUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (String) auth.getCredentials(); // userId stored in credentials
    }
}