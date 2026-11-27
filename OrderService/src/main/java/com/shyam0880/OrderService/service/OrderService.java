package com.shyam0880.OrderService.service;

import com.shyam0880.OrderService.dto.OrderRequest;
import com.shyam0880.OrderService.dto.OrderResponse;

import java.util.List;

public interface OrderService {

    List<OrderResponse> getAllOrders();

    OrderResponse getOrderById(Long id);

    List<OrderResponse> getOrderByUserId(Long userId);

    OrderResponse createOrder(OrderRequest order);

    void deleteOrder(Long id);
}
