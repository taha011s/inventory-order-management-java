package com.inventory.dao;

import com.inventory.config.DatabaseConfig;
import com.inventory.exception.InsufficientStockException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.model.Order;
import com.inventory.model.OrderItem;
import com.inventory.model.RevenueReport;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO {
    public int placeOrder(int customerId, int productId, int quantity) throws SQLException {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Order quantity must be positive");
        }
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BigDecimal price = lockProduct(conn, productId, quantity);
                BigDecimal total = price.multiply(BigDecimal.valueOf(quantity));
                int orderId = insertOrder(conn, customerId, total);
                insertItem(conn, orderId, productId, quantity, price);
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE products SET stock_qty = stock_qty - ? WHERE id = ?")) {
                    stmt.setInt(1, quantity);
                    stmt.setInt(2, productId);
                    if (stmt.executeUpdate() != 1) {
                        throw new SQLException("Stock update failed for product " + productId);
                    }
                }
                conn.commit();
                return orderId;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private BigDecimal lockProduct(Connection conn, int productId, int quantity) throws SQLException {
        String sql = "SELECT unit_price, stock_qty FROM products WHERE id = ? FOR UPDATE";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new ResourceNotFoundException("Product", productId);
                }
                int stock = rs.getInt("stock_qty");
                if (stock < quantity) {
                    throw new InsufficientStockException(productId, quantity, stock);
                }
                return rs.getBigDecimal("unit_price");
            }
        }
    }

    private int insertOrder(Connection conn, int customerId, BigDecimal total) throws SQLException {
        String sql = "INSERT INTO orders (customer_id, status, total_amount) VALUES (?, 'CONFIRMED', ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, customerId);
            stmt.setBigDecimal(2, total);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Missing generated order ID");
                }
                return keys.getInt(1);
            }
        }
    }

    private void insertItem(Connection conn, int orderId, int productId, int quantity, BigDecimal price)
            throws SQLException {
        String sql = "INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, orderId);
            stmt.setInt(2, productId);
            stmt.setInt(3, quantity);
            stmt.setBigDecimal(4, price);
            stmt.executeUpdate();
        }
    }

    public List<Order> findRecentOrders() throws SQLException {
        // Limit orders before joining so the final order always has all its items.
        String sql = """
                SELECT o.id, o.customer_id, c.name AS customer_name, o.order_date, o.status,
                       o.total_amount, oi.id AS item_id, oi.product_id, p.name AS product_name,
                       oi.quantity, oi.unit_price
                FROM (SELECT id, customer_id, order_date, status, total_amount
                      FROM orders ORDER BY order_date DESC, id DESC LIMIT 20) o
                INNER JOIN customers c ON c.id = o.customer_id
                INNER JOIN order_items oi ON oi.order_id = o.id
                INNER JOIN products p ON p.id = oi.product_id
                ORDER BY o.order_date DESC, o.id DESC, oi.id
                """;
        List<Order> orders = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            boolean hasRow = rs.next();
            while (hasRow) {
                int id = rs.getInt("id");
                int customerId = rs.getInt("customer_id");
                String customer = rs.getString("customer_name");
                LocalDateTime date = rs.getTimestamp("order_date").toLocalDateTime();
                String status = rs.getString("status");
                BigDecimal total = rs.getBigDecimal("total_amount");
                List<OrderItem> items = new ArrayList<>();
                do {
                    items.add(new OrderItem(rs.getInt("item_id"), id, rs.getInt("product_id"),
                            rs.getString("product_name"), rs.getInt("quantity"), rs.getBigDecimal("unit_price")));
                    hasRow = rs.next();
                } while (hasRow && rs.getInt("id") == id);
                orders.add(new Order(id, customerId, customer, date, status, total, items));
            }
        }
        return orders;
    }

    public List<RevenueReport> getRevenueByCategory() throws SQLException {
        String sql = """
                SELECT p.category, SUM(oi.quantity * oi.unit_price) AS revenue,
                       COUNT(DISTINCT o.id) AS order_count
                FROM orders o
                INNER JOIN order_items oi ON oi.order_id = o.id
                INNER JOIN products p ON p.id = oi.product_id
                WHERE o.status <> 'CANCELLED'
                GROUP BY p.category
                ORDER BY revenue DESC, p.category
                """;
        List<RevenueReport> reports = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                reports.add(new RevenueReport(rs.getString("category"), rs.getBigDecimal("revenue"),
                        rs.getLong("order_count")));
            }
        }
        return reports;
    }
}
