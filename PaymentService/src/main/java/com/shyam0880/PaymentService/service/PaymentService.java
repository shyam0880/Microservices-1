package com.shyam0880.PaymentService.service;

import com.shyam0880.PaymentService.dto.PaymentRequest;
import com.shyam0880.PaymentService.dto.PaymentResponse;

import java.util.List;

public interface PaymentService {

    PaymentResponse processPayment(PaymentRequest request);

    PaymentResponse getPaymentById(Long id);

    List<PaymentResponse> getPaymentsByOrderId(Long orderId);
}
