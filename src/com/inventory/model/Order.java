package com.inventory.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class Order {
    private final int id;
    private final int customerId;
    private final String customerName;
    private final LocalDateTime orderDate;
    private final String status;
    private final BigDecimal totalAmount;
    private final List<OrderItem> items;

    public Order(int id, int customerId, String customerName, LocalDateTime orderDate,
            String status, BigDecimal totalAmount, List<OrderItem> items) {
        this.id = id;
        this.customerId = customerId;
        this.customerName = customerName;
        this.orderDate = orderDate;
        this.status = status;
        this.totalAmount = totalAmount;
        this.items = List.copyOf(items);
    }

    public int getId() {
        return id;
    }

    public int getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}
