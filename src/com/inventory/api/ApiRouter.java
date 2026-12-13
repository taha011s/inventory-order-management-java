package com.inventory.api;

import com.inventory.dao.CustomerDAO;
import com.inventory.dao.OrderDAO;
import com.inventory.dao.ProductDAO;
import com.inventory.exception.InsufficientStockException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.model.Customer;
import com.inventory.model.Product;
import com.inventory.service.InventoryService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class ApiRouter {
    private final InventoryService inventory = new InventoryService();
    private final CustomerDAO customers = new CustomerDAO();
    private final OrderDAO orders = new OrderDAO();
    private final ProductDAO products = new ProductDAO();

    public void register(HttpServer server) {
        server.createContext("/api/", this::handle);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                route(exchange);
            } catch (InsufficientStockException e) {
                error(exchange, 409, "Order rolled back. " + e.getMessage());
            } catch (ResourceNotFoundException e) {
                error(exchange, 404, e.getMessage());
            } catch (IllegalArgumentException e) {
                error(exchange, 400, e.getMessage());
            } catch (SQLException e) {
                switch (e.getErrorCode()) {
                    case 1062 -> error(exchange, 409, "This SKU or email already exists.");
                    case 1452 -> error(exchange, 404, "Customer or product not found.");
                    case 1264, 1406, 3819 -> error(exchange, 400, "Value outside the allowed range.");
                    default -> {
                        System.err.println("Database error, SQL state " + e.getSQLState());
                        error(exchange, 500, "Could not complete the database request.");
                    }
                }
            } catch (RuntimeException e) {
                e.printStackTrace();
                error(exchange, 500, "Unexpected server error.");
            }
        }
    }

    private void route(HttpExchange ex) throws IOException, SQLException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        if (path.matches("/api/products/[0-9]+/stock")) {
            if (!method.equals("PUT")) {
                methodError(ex, "PUT");
                return;
            }
            int id = integer(path.split("/")[3], "id", 1);
            int stock = integer(body(ex).get("stockQty"), "stockQty", 0);
            if (!inventory.updateStock(id, stock)) throw new ResourceNotFoundException("Product", id);
            send(ex, 200, Map.of("id", id, "stockQty", stock));
            return;
        }

        boolean report = path.equals("/api/reports/low-stock") || path.equals("/api/reports/revenue");
        if (!report && !path.equals("/api/products") && !path.equals("/api/customers")
                && !path.equals("/api/orders")) {
            error(ex, 404, "Unknown endpoint.");
        } else if (method.equals("GET")) {
            Object rows = switch (path) {
                case "/api/products" -> search(ex.getRequestURI().getRawQuery());
                case "/api/customers" -> customers.findAll();
                case "/api/orders" -> orders.findRecentOrders();
                case "/api/reports/low-stock" -> products.findLowStockFromView();
                case "/api/reports/revenue" -> orders.getRevenueByCategory();
                default -> throw new IllegalStateException();
            };
            send(ex, 200, rows);
        } else if (method.equals("POST") && !report) {
            Map<String, String> data = body(ex);
            int id = switch (path) {
                case "/api/products" -> inventory.addProduct(new Product(
                        field(data, "sku", 64), field(data, "name", 150), field(data, "category", 80),
                        price(data), integer(data.get("stockQty"), "stockQty", 0),
                        integer(data.get("reorderLevel"), "reorderLevel", 0)));
                case "/api/customers" -> customers.insert(new Customer(
                        field(data, "name", 120), field(data, "email", 254), field(data, "phone", 25)));
                case "/api/orders" -> inventory.placeOrder(
                        integer(data.get("customerId"), "customerId", 1),
                        integer(data.get("productId"), "productId", 1),
                        integer(data.get("quantity"), "quantity", 1));
                default -> throw new IllegalStateException();
            };
            send(ex, 201, Map.of("id", id));
        } else {
            methodError(ex, report ? "GET" : "GET, POST");
        }
    }

    private java.util.List<Product> search(String rawQuery) throws SQLException {
        Map<String, String> params = new HashMap<>();
        if (rawQuery != null) {
            for (String pair : rawQuery.split("&")) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2) {
                    params.put(URLDecoder.decode(parts[0], UTF_8), URLDecoder.decode(parts[1], UTF_8));
                }
            }
        }
        String q = params.getOrDefault("q", "").trim();
        String category = params.getOrDefault("category", "").trim();
        inventory.refresh();
        var rows = q.isEmpty() && !category.isEmpty()
                ? inventory.filterByCategory(category) : inventory.searchProducts(q);
        return rows.stream()
                .filter(p -> category.isEmpty() || p.getCategory().equalsIgnoreCase(category))
                .sorted(Comparator.comparingInt(Product::getId))
                .toList();
    }

    private static Map<String, String> body(HttpExchange ex) throws IOException {
        byte[] bytes = ex.getRequestBody().readNBytes(16385);
        if (bytes.length > 16384) throw new IllegalArgumentException("Request body too large.");
        return JsonUtil.parse(new String(bytes, UTF_8));
    }

    private static String field(Map<String, String> data, String key, int max) {
        String value = data.get(key);
        if (value == null || value.isBlank() || value.length() > max) {
            throw new IllegalArgumentException(key + " must contain 1 to " + max + " characters.");
        }
        return value.strip();
    }

    private static int integer(String value, String key, int min) {
        try {
            int number = Integer.parseInt(value);
            if (number >= min) return number;
        } catch (NumberFormatException ignored) {
            // Use the same field-specific message for missing and out-of-range values.
        }
        throw new IllegalArgumentException(key + " must be a whole number of at least " + min + ".");
    }

    private static BigDecimal price(Map<String, String> data) {
        String value = field(data, "unitPrice", 11);
        if (!value.matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Enter a non-negative price with up to two decimal places.");
        }
        return new BigDecimal(value);
    }

    private static void methodError(HttpExchange ex, String allowed) throws IOException {
        ex.getResponseHeaders().set("Allow", allowed);
        error(ex, 405, "Method not allowed.");
    }

    private static void error(HttpExchange ex, int status, String message) throws IOException {
        send(ex, status, Map.of("error", message));
    }

    private static void send(HttpExchange ex, int status, Object data) throws IOException {
        byte[] bytes = JsonUtil.json(data).getBytes(UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }
}
