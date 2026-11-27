package com.shyam0880.OrderService.dto;

import java.math.BigDecimal;

public class OrderRequest {

    private Long userId;
    private String productName;
    private Integer quantity;
    private BigDecimal amount;

    public OrderRequest() {}

    public OrderRequest(Long userId, String productName, Integer quantity, BigDecimal amount) {
        this.userId = userId;
        this.productName = productName;
        this.quantity = quantity;
        this.amount = amount;
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
