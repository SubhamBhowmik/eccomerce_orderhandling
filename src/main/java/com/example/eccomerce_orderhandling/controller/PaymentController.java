package com.example.eccomerce_orderhandling.controller;


import com.example.eccomerce_orderhandling.service.OrderService;
import com.example.eccomerce_orderhandling.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.HmacUtils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final OrderService orderService;


    @Value("${razorpay.key.secret}")
    private String keySecret;

    // Frontend calls this after user pays
    @PostMapping("/verify")
    public ResponseEntity<?> verifyPayment(@RequestBody Map<String, String> body) {
        String razorpayOrderId  = body.get("razorpayOrderId");
        String razorpayPaymentId = body.get("razorpayPaymentId");
        String razorpaySignature = body.get("razorpaySignature");

        // Verify signature
        boolean valid = paymentService.verifyPayment(
                razorpayOrderId, razorpayPaymentId, razorpaySignature
        );

        if (!valid) {
            log.error("Payment verification failed for: {}", razorpayOrderId);
            return ResponseEntity.status(400)
                    .body(Map.of("error", "Payment verification failed"));
        }
        log.info("Signature valid: {}", valid); // ← add this
        // Confirm order
        log.info("Calling confirmOrder..."); // ← add this
        orderService.confirmOrder(razorpayOrderId, razorpayPaymentId);
        log.info("Order confirmed ✅"); // ← add this
        return ResponseEntity.ok(Map.of(
                "message", "Payment successful",
                "transactionId", razorpayPaymentId
        ));
    }

    // Razorpay calls this webhook
    @PostMapping("/webhook")
    public ResponseEntity<?> handleWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Razorpay-Signature") String signature) {

        // ✅ Verify webhook signature (CRITICAL)
        if (!paymentService.verifyWebhookSignature(payload, signature)) {
            log.error("Invalid webhook signature!");
            return ResponseEntity.status(400).body("Invalid signature");
        }

        JSONObject event = new JSONObject(payload);
        String eventType = event.getString("event");

        if ("payment.captured".equals(eventType)) {
            String razorpayOrderId = event
                    .getJSONObject("payload")
                    .getJSONObject("payment")
                    .getJSONObject("entity")
                    .getString("order_id");

            String paymentId = event
                    .getJSONObject("payload")
                    .getJSONObject("payment")
                    .getJSONObject("entity")
                    .getString("id");

            orderService.confirmOrder(razorpayOrderId, paymentId);
            log.info("Payment captured: {}", razorpayOrderId);
        }

        return ResponseEntity.ok("OK");
    }

    // PaymentController.java — add this test helper
    @GetMapping("/test-signature")
    public ResponseEntity<?> generateTestSignature(
            @RequestParam String razorpayOrderId,
            @RequestParam String razorpayPaymentId) {

        String payload = razorpayOrderId + "|" + razorpayPaymentId;
        String signature = HmacUtils.hmacSha256Hex(keySecret, payload);

        return ResponseEntity.ok(Map.of(
                "razorpayOrderId", razorpayOrderId,
                "razorpayPaymentId", razorpayPaymentId,
                "razorpaySignature", signature
        ));
    }
}
