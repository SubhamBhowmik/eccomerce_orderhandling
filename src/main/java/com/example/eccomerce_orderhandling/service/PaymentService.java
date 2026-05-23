package com.example.eccomerce_orderhandling.service;


import com.example.eccomerce_orderhandling.models.Order;
import com.example.eccomerce_orderhandling.repository.OrderRepository;
import com.razorpay.RazorpayClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.HmacUtils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final RazorpayClient razorpayClient;
    private final OrderRepository orderRepository;
    private final OrderService orderService;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    @Value("${razorpay.webhook.secret}")
    private String webhookSecret;

    // Create Razorpay order
    public Map<String, Object> createPaymentOrder(Order order) throws Exception {
        JSONObject options = new JSONObject();
        options.put("amount", (int)(order.getTotalAmount() * 100)); // paise
        options.put("currency", "INR");
        options.put("receipt", order.getId());
        options.put("payment_capture", 1);

        com.razorpay.Order razorpayOrder =
                razorpayClient.orders.create(options);

        // Save razorpay order id
        order.setRazorpayOrderId(razorpayOrder.get("id"));
        orderRepository.save(order);

        return Map.of(
                "orderId", order.getId(),
                "razorpayOrderId", razorpayOrder.get("id").toString(),
                "amount", order.getTotalAmount(),
                "currency", "INR"
        );
    }

    // Verify payment from frontend callback
    public boolean verifyPayment(String razorpayOrderId,
                                 String razorpayPaymentId,
                                 String razorpaySignature) {
        String payload = razorpayOrderId + "|" + razorpayPaymentId;
        String expected = HmacUtils.hmacSha256Hex(keySecret, payload);
        return expected.equals(razorpaySignature);
    }

    // Verify webhook signature
    public boolean verifyWebhookSignature(String payload, String signature) {
        String expected = HmacUtils.hmacSha256Hex(webhookSecret, payload);
        return expected.equals(signature);
    }

    // Initiate refund
    public void initiateRefund(Order order) throws Exception {
        JSONObject refundRequest = new JSONObject();
        refundRequest.put("speed", "normal");

        razorpayClient.payments.refund(
                order.getTransactionId(), refundRequest
        );

        log.info("Refund initiated for order: {} | transaction: {}",
                order.getId(), order.getTransactionId());
    }
}
