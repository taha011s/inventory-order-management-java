package com.inventory.api;

import com.inventory.model.Customer;
import com.inventory.model.Order;
import com.inventory.model.OrderItem;
import com.inventory.model.Product;
import com.inventory.model.RevenueReport;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.regex.Pattern;

public final class JsonUtil {
    private JsonUtil() {}

    public static String json(Object value) {
        if (value == null) return "null";
        if (value instanceof String || value instanceof LocalDateTime) return quote(value.toString());
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Iterable<?> rows) {
            StringJoiner result = new StringJoiner(",", "[", "]");
            for (Object row : rows) result.add(json(row));
            return result.toString();
        }
        if (value instanceof Map<?, ?> fields) {
            StringJoiner result = new StringJoiner(",", "{", "}");
            fields.forEach((key, item) -> result.add(quote(key.toString()) + ":" + json(item)));
            return result.toString();
        }
        if (value instanceof Product p) {
            return json(Map.of("id", p.getId(), "sku", p.getSku(), "name", p.getName(),
                    "category", p.getCategory(), "unitPrice", p.getUnitPrice(), "stockQty", p.getStockQty(),
                    "reorderLevel", p.getReorderLevel(), "createdAt", jsonDate(p.getCreatedAt())));
        }
        if (value instanceof Customer c) {
            return json(Map.of("id", c.getId(), "name", c.getName(), "email", c.getEmail(),
                    "phone", c.getPhone(), "createdAt", jsonDate(c.getCreatedAt())));
        }
        if (value instanceof Order o) {
            return json(Map.of("id", o.getId(), "customerId", o.getCustomerId(),
                    "customerName", o.getCustomerName(), "orderDate", o.getOrderDate(),
                    "status", o.getStatus(), "totalAmount", o.getTotalAmount(), "items", o.getItems()));
        }
        if (value instanceof OrderItem i) {
            return json(Map.of("id", i.getId(), "orderId", i.getOrderId(), "productId", i.getProductId(),
                    "productName", i.getProductName(), "quantity", i.getQuantity(), "unitPrice", i.getUnitPrice()));
        }
        if (value instanceof RevenueReport r) {
            return json(Map.of("category", r.getCategory(), "revenue", r.getRevenue(), "orderCount", r.getOrderCount()));
        }
        throw new IllegalStateException("Unsupported JSON type");
    }

    private static String jsonDate(LocalDateTime date) {
        return date == null ? "" : date.toString();
    }

    private static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '"' || ch == '\\') out.append('\\').append(ch);
            else if (ch < 32 || Character.isSurrogate(ch)) out.append(String.format("\\u%04x", (int) ch));
            else out.append(ch);
        }
        return out.append('"').toString();
    }

    public static Map<String, String> parse(String body) {
        return new Parser(body).object();
    }

    // Request bodies contain a single object with scalar fields.
    private static final class Parser {
        private static final Pattern SCALAR = Pattern.compile(
                "true|false|null|-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");
        private final String input;
        private int pos;

        Parser(String input) {
            this.input = input;
        }

        Map<String, String> object() {
            Map<String, String> fields = new HashMap<>();
            if (!take('{')) throw invalid();
            if (!take('}')) {
                do {
                    String key = string();
                    if (fields.containsKey(key) || !take(':')) throw invalid();
                    fields.put(key, scalar());
                } while (take(','));
                if (!take('}')) throw invalid();
            }
            whitespace();
            if (pos != input.length()) throw invalid();
            return fields;
        }

        private String scalar() {
            whitespace();
            if (pos < input.length() && input.charAt(pos) == '"') return string();
            var matcher = SCALAR.matcher(input).region(pos, input.length());
            if (!matcher.lookingAt()) throw invalid();
            pos = matcher.end();
            return matcher.group().equals("null") ? null : matcher.group();
        }

        private String string() {
            if (!take('"')) throw invalid();
            StringBuilder text = new StringBuilder();
            while (pos < input.length()) {
                char ch = input.charAt(pos++);
                if (ch == '"') return text.toString();
                if (ch < 32) throw invalid();
                if (ch == '\\') {
                    if (pos == input.length()) throw invalid();
                    char escape = input.charAt(pos++);
                    if (escape == 'u') {
                        if (pos + 4 > input.length()) throw invalid();
                        String hex = input.substring(pos, pos + 4);
                        if (!hex.matches("[0-9A-Fa-f]{4}")) throw invalid();
                        ch = (char) Integer.parseInt(hex, 16);
                        pos += 4;
                    } else {
                        int index = "\"\\/bfnrt".indexOf(escape);
                        if (index < 0) throw invalid();
                        ch = "\"\\/\b\f\n\r\t".charAt(index);
                    }
                }
                text.append(ch);
            }
            throw invalid();
        }

        private void whitespace() {
            while (pos < input.length() && " \n\r\t".indexOf(input.charAt(pos)) >= 0) pos++;
        }

        private boolean take(char expected) {
            whitespace();
            if (pos == input.length() || input.charAt(pos) != expected) return false;
            pos++;
            return true;
        }

        private IllegalArgumentException invalid() {
            return new IllegalArgumentException("Expected a flat JSON object at position " + pos);
        }
    }
}
