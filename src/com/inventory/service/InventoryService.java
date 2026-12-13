package com.inventory.service;

import com.inventory.dao.OrderDAO;
import com.inventory.dao.ProductDAO;
import com.inventory.model.Product;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

public class InventoryService {
    private final ProductDAO products = new ProductDAO();
    private final OrderDAO orders = new OrderDAO();
    private final HashMap<String, Product> bySku = new HashMap<>();
    private boolean stale = true;

    // Call after changes made outside this service instance.
    public synchronized void refresh() throws SQLException {
        List<Product> rows = products.findAll();
        bySku.clear();
        for (Product product : rows) {
            bySku.put(normalize(product.getSku()), product);
        }
        stale = false;
    }

    private void ensureLoaded() throws SQLException {
        if (stale) {
            refresh();
        }
    }

    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    public synchronized Optional<Product> findBySkuOptional(String sku) throws SQLException {
        ensureLoaded();
        return Optional.ofNullable(bySku.get(normalize(sku)));
    }

    public synchronized List<Product> filterByCategory(String category) throws SQLException {
        ensureLoaded();
        return bySku.values().stream()
                .filter(p -> p.getCategory().equalsIgnoreCase(category))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public synchronized List<Product> searchProducts(String query) throws SQLException {
        ensureLoaded();
        String term = normalize(query.trim());
        return bySku.values().stream()
                .filter(p -> normalize(p.getName()).contains(term)
                        || normalize(p.getSku()).contains(term)
                        || normalize(p.getCategory()).contains(term))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public synchronized BigDecimal getTotalInventoryValuation() throws SQLException {
        ensureLoaded();
        return bySku.values().stream()
                .map(p -> p.getUnitPrice().multiply(BigDecimal.valueOf(p.getStockQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Invalidate after successful writes so a failed reload cannot mask a committed order.
    public synchronized int addProduct(Product product) throws SQLException {
        int id = products.insert(product);
        stale = true;
        return id;
    }

    public synchronized boolean updateStock(int id, int stockQty) throws SQLException {
        boolean updated = products.updateStock(id, stockQty);
        stale = true;
        return updated;
    }

    public synchronized boolean deleteProduct(int id) throws SQLException {
        boolean deleted = products.delete(id);
        stale = true;
        return deleted;
    }

    public synchronized int placeOrder(int customerId, int productId, int quantity) throws SQLException {
        int id = orders.placeOrder(customerId, productId, quantity);
        stale = true;
        return id;
    }
}
