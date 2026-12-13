package com.inventory.exception;

public class InsufficientStockException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public InsufficientStockException(int productId, int requested, int available) {
        super("Product " + productId + " has " + available + " units available, requested " + requested);
    }
}
