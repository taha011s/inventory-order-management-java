CREATE DATABASE IF NOT EXISTS inventory_db;
USE inventory_db;

CREATE TABLE IF NOT EXISTS products (
    id INT AUTO_INCREMENT PRIMARY KEY,
    sku VARCHAR(64) NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(80) NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL CHECK (unit_price >= 0),
    stock_qty INT NOT NULL CHECK (stock_qty >= 0),
    reorder_level INT NOT NULL CHECK (reorder_level >= 0),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX idx_products_sku (sku),
    INDEX idx_products_category (category)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS customers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    phone VARCHAR(25) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS orders (
    id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    order_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED')),
    total_amount DECIMAL(12,2) NOT NULL CHECK (total_amount >= 0),
    FOREIGN KEY (customer_id) REFERENCES customers(id),
    INDEX idx_orders_customer_id (customer_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS order_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    product_id INT NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    unit_price DECIMAL(10,2) NOT NULL CHECK (unit_price >= 0),
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB;

CREATE OR REPLACE VIEW low_stock_products AS
SELECT id, sku, name, category, stock_qty, reorder_level
FROM products
WHERE stock_qty <= reorder_level
ORDER BY stock_qty ASC;

-- Fixed sample IDs keep references stable. Re-running preserves existing stock.
START TRANSACTION;

INSERT INTO products (id, sku, name, category, unit_price, stock_qty, reorder_level) VALUES
    (1, 'SSD-NV-1T', '1 TB NVMe SSD', 'Storage', 79.99, 24, 8),
    (2, 'RAM-D4-16', '16 GB DDR4 Memory', 'Components', 35.50, 5, 5),
    (3, 'CAB-C-2M', 'USB-C Cable 2 m', 'Cables', 9.99, 80, 20),
    (4, 'HUB-C-07', '7-Port USB-C Hub', 'Peripherals', 42.00, 3, 6),
    (5, 'NET-SW-08', '8-Port Gigabit Switch', 'Networking', 29.95, 18, 4),
    (6, 'CAB-CAT6-5', 'Cat6 Patch Cable 5 m', 'Cables', 6.50, 60, 15),
    (7, 'PSU-650-B', '650 W ATX Power Supply', 'Components', 64.90, 0, 4),
    (8, 'KBD-MECH', 'Mechanical Keyboard', 'Peripherals', 55.00, 16, 5),
    (9, 'SD-XC-128', '128 GB microSDXC Card', 'Storage', 14.75, 45, 10)
ON DUPLICATE KEY UPDATE id = products.id;

INSERT INTO customers (id, name, email, phone) VALUES
    (1, 'Riya Shah', 'riya@example.com', '+1-202-555-0101'),
    (2, 'Daniel Lee', 'daniel@example.com', '+1-202-555-0102'),
    (3, 'Priya Rao', 'priya@example.com', '+1-202-555-0103'),
    (4, 'Sam Ortiz', 'sam@example.com', '+1-202-555-0104')
ON DUPLICATE KEY UPDATE id = customers.id;

INSERT INTO orders (id, customer_id, order_date, status, total_amount) VALUES
    (1, 1, '2026-01-12 10:15:00', 'DELIVERED', 150.99),
    (2, 2, '2026-01-15 14:30:00', 'SHIPPED', 55.95),
    (3, 3, '2026-01-16 09:20:00', 'CONFIRMED', 61.98)
ON DUPLICATE KEY UPDATE id = orders.id;

INSERT INTO order_items (id, order_id, product_id, quantity, unit_price) VALUES
    (1, 1, 1, 1, 79.99),
    (2, 1, 2, 2, 35.50),
    (3, 2, 5, 1, 29.95),
    (4, 2, 6, 4, 6.50),
    (5, 3, 4, 1, 42.00),
    (6, 3, 3, 2, 9.99)
ON DUPLICATE KEY UPDATE id = order_items.id;

COMMIT;
