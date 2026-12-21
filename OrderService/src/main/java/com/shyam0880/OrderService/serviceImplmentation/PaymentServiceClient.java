package com.shyam0880.OrderService.serviceImplmentation;

import com.shyam0880.OrderService.dto.PaymentRequest;
import com.shyam0880.OrderService.dto.PaymentResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Component
public class PaymentServiceClient {

    private final RestClient restClient;

    public PaymentServiceClient(RestClient.Builder restClientBuilder,
                                @Value("${payment-service.base-url}") String paymentServiceBaseUrl) {
        this.restClient = restClientBuilder.baseUrl(paymentServiceBaseUrl).build();
    }

    public boolean processPayment(Long orderId, Long userId, BigDecimal amount) {
        try {
            PaymentRequest request = new PaymentRequest(orderId, userId, amount);
            PaymentResponse response = restClient.post()
                    .uri("/api/payments")
                    .body(request)
                    .retrieve()
                    .body(PaymentResponse.class);
            return response != null && "SUCCESS".equals(response.getStatus());
        } catch (ResourceAccessException e) {
            // payment-service unreachable — treat as failed, order stays FAILED
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
