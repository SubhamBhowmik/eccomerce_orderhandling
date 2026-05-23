package com.example.eccomerce_orderhandling.service;

import com.example.eccomerce_orderhandling.exception.OutOfStockException;
import com.example.eccomerce_orderhandling.models.CartItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductStockService {

    private final RestTemplate restTemplate;

    @Value("${app.ecommerce.service.url}")
    private String ecommerceServiceUrl;

    @Value("${internal.service.key}")
    private String internalServiceKey;

    public void checkAndDecrementStock(CartItem item) { // ← no authToken param
        String url = ecommerceServiceUrl +
                "/api/products/" + item.getProductId() + "/decrement-stock";

        log.info("Calling stock API: {}", url);

        HttpHeaders headers = new HttpHeaders();
        // ✅ Use internal service key — not user JWT
        headers.set("X-Internal-Service-Key", internalServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Integer>> request = new HttpEntity<>(
                Map.of("quantity", item.getQuantity()), headers
        );

        try {
            ResponseEntity<Map> response = restTemplate.exchange(
                    url, HttpMethod.POST, request, Map.class
            );
            log.info("Stock decremented: {} | remaining: {}",
                    item.getProductName(),
                    response.getBody().get("remainingStock"));

        } catch (HttpClientErrorException.Conflict e) {
            throw new OutOfStockException(
                    item.getProductName() + " is out of stock"
            );
        } catch (Exception e) {
            log.error("Stock call failed: {} | {}",
                    e.getMessage(), e.getClass().getName());
            throw new OutOfStockException(
                    "Could not verify stock for: " + item.getProductName()
            );
        }
    }

    public void restoreStock(CartItem item) {
        String url = ecommerceServiceUrl +
                "/api/products/" + item.getProductId() + "/restore-stock";

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Service-Key", internalServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Integer>> request = new HttpEntity<>(
                Map.of("quantity", item.getQuantity()), headers
        );

        try {
            restTemplate.exchange(url, HttpMethod.POST, request, Map.class);
            log.info("Stock restored: {} | quantity: {}",
                    item.getProductName(), item.getQuantity());
        } catch (Exception e) {
            // Critical! Log for manual intervention
            log.error("CRITICAL: Stock restore failed for: {} | qty: {} | error: {}",
                    item.getProductName(), item.getQuantity(), e.getMessage());
        }
    }
}
