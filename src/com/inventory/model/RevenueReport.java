package com.inventory.model;

import java.math.BigDecimal;

public final class RevenueReport {
    private final String category;
    private final BigDecimal revenue;
    private final long orderCount;

    public RevenueReport(String category, BigDecimal revenue, long orderCount) {
        this.category = category;
        this.revenue = revenue;
        this.orderCount = orderCount;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }

    public long getOrderCount() {
        return orderCount;
    }
}
