package com.example.eccomerce_orderhandling.service;


import com.example.eccomerce_orderhandling.event.NotificationEvent;
import com.example.eccomerce_orderhandling.event.NotificationType;
import com.example.eccomerce_orderhandling.models.Order;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationEventPublisher {

    private final KafkaTemplate<String, NotificationEvent> kafkaTemplate;

    public void orderPlaced(Order order) {
        publish("order-events", order.getUserId(),
                NotificationEvent.builder()
                        .type(NotificationType.ORDER_PLACED)
                        .userId(order.getUserId())
                        .userEmail(order.getUserEmail())
                        .username(order.getUsername())
                        .priority("HIGH")
                        .data(Map.of(
                                "orderId", order.getId(),
                                "transactionId", order.getTransactionId(),
                                "items", order.getItems(),
                                "total", order.getTotalAmount(),
                                "shippingAddress", order.getShippingAddress()
                        ))
                        .build());
    }

    public void orderShipped(Order order) {
        publish("order-events", order.getUserId(),
                NotificationEvent.builder()
                        .type(NotificationType.ORDER_SHIPPED)
                        .userId(order.getUserId())
                        .userEmail(order.getUserEmail())
                        .username(order.getUsername())
                        .priority("HIGH")
                        .data(Map.of(
                                "orderId", order.getId(),
                                "trackingId", order.getTrackingId()
                        ))
                        .build());
    }

    public void orderDelivered(Order order) {
        publish("order-events", order.getUserId(),
                NotificationEvent.builder()
                        .type(NotificationType.ORDER_DELIVERED)
                        .userId(order.getUserId())
                        .userEmail(order.getUserEmail())
                        .username(order.getUsername())
                        .priority("NORMAL")
                        .data(Map.of("orderId", order.getId()))
                        .build());
    }

    public void orderCancelled(Order order) {
        publish("order-events", order.getUserId(),
                NotificationEvent.builder()
                        .type(NotificationType.ORDER_CANCELLED)
                        .userId(order.getUserId())
                        .userEmail(order.getUserEmail())
                        .username(order.getUsername())
                        .priority("HIGH")
                        .data(Map.of(
                                "orderId", order.getId(),
                                "reason", order.getCancellationReason()
                        ))
                        .build());
    }

    private void publish(String topic, String key, NotificationEvent event) {
        event.setEventId(UUID.randomUUID().toString());
        event.setTimestamp(LocalDateTime.now());
        kafkaTemplate.send(topic, key, event)
                .whenComplete((result, ex) -> {
                    if (ex != null) log.error("Publish failed: {}", ex.getMessage());
                    else log.info("Published: {} | partition: {}",
                            event.getType(),
                            result.getRecordMetadata().partition());
                });
    }
}