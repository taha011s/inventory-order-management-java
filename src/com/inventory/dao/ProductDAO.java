package com.inventory.dao;

import com.inventory.config.DatabaseConfig;
import com.inventory.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductDAO {
    private static final String SELECT_ALL =
            "SELECT id, sku, name, category, unit_price, stock_qty, reorder_level, created_at FROM products";

    public List<Product> findAll() throws SQLException {
        return list(SELECT_ALL + " ORDER BY id");
    }

    public List<Product> findLowStockFromView() throws SQLException {
        return list("""
                SELECT l.id, l.sku, l.name, l.category, p.unit_price, l.stock_qty, l.reorder_level, p.created_at
                FROM low_stock_products l
                INNER JOIN products p ON p.id = l.id
                ORDER BY l.stock_qty, l.id
                """);
    }

    private List<Product> list(String sql) throws SQLException {
        List<Product> products = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                products.add(mapRow(rs));
            }
        }
        return products;
    }

    public Optional<Product> findById(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(SELECT_ALL + " WHERE id = ?")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public Optional<Product> findBySku(String sku) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(SELECT_ALL + " WHERE sku = ?")) {
            stmt.setString(1, sku);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public int insert(Product product) throws SQLException {
        String sql = "INSERT INTO products (sku, name, category, unit_price, stock_qty, reorder_level)"
                + " VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, product.getSku());
            stmt.setString(2, product.getName());
            stmt.setString(3, product.getCategory());
            stmt.setBigDecimal(4, product.getUnitPrice());
            stmt.setInt(5, product.getStockQty());
            stmt.setInt(6, product.getReorderLevel());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Missing generated product ID");
                }
                return keys.getInt(1);
            }
        }
    }

    public boolean updateStock(int id, int stockQty) throws SQLException {
        String sql = "UPDATE products SET stock_qty = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, stockQty);
            stmt.setInt(2, id);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean delete(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM products WHERE id = ?")) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() == 1;
        }
    }

    private Product mapRow(ResultSet rs) throws SQLException {
        return new Product(rs.getInt("id"), rs.getString("sku"), rs.getString("name"),
                rs.getString("category"), rs.getBigDecimal("unit_price"), rs.getInt("stock_qty"),
                rs.getInt("reorder_level"), rs.getTimestamp("created_at").toLocalDateTime());
    }
}
