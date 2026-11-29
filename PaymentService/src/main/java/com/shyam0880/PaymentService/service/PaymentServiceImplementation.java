package com.shyam0880.PaymentService.service;

import com.shyam0880.PaymentService.dto.PaymentRequest;
import com.shyam0880.PaymentService.dto.PaymentResponse;
import com.shyam0880.PaymentService.entity.Payment;
import com.shyam0880.PaymentService.enums.PaymentStatus;
import com.shyam0880.PaymentService.exception.PaymentNotFoundException;
import com.shyam0880.PaymentService.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PaymentServiceImplementation implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final UserServiceClient userServiceClient;

    public PaymentServiceImplementation(PaymentRepository paymentRepository, UserServiceClient userServiceClient) {
        this.paymentRepository = paymentRepository;
        this.userServiceClient = userServiceClient;
    }

    @Override
    public PaymentResponse processPayment(PaymentRequest request) {
        Payment payment = new Payment();
        payment.setOrderId(request.getOrderId());
        payment.setUserId(request.getUserId());
        payment.setAmount(request.getAmount());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment = paymentRepository.save(payment);

        boolean deducted = userServiceClient.deductBalance(request.getUserId(), request.getAmount());
        payment.setPaymentStatus(deducted ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
        payment = paymentRepository.save(payment);

        return toResponse(payment);
    }

    @Override
    public PaymentResponse getPaymentById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Payment with id " + id + " not found"));
        return toResponse(payment);
    }

    @Override
    public List<PaymentResponse> getPaymentsByOrderId(Long orderId) {
        return paymentRepository.findByOrderId(orderId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getUserId(),
                payment.getAmount(),
                payment.getPaymentStatus(),
                payment.getCreatedAt()
        );
    }
}
