package com.inventory.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class Product {
    private final int id;
    private final String sku;
    private final String name;
    private final String category;
    private final BigDecimal unitPrice;
    private final int stockQty;
    private final int reorderLevel;
    private final LocalDateTime createdAt;

    public Product(String sku, String name, String category, BigDecimal unitPrice, int stockQty, int reorderLevel) {
        this(0, sku, name, category, unitPrice, stockQty, reorderLevel, null);
    }

    public Product(int id, String sku, String name, String category,
            BigDecimal unitPrice, int stockQty, int reorderLevel, LocalDateTime createdAt) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.unitPrice = unitPrice;
        this.stockQty = stockQty;
        this.reorderLevel = reorderLevel;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getStockQty() {
        return stockQty;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
