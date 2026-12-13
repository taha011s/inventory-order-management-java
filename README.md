# Inventory & Order Management System

StockLedger is a Core Java, MySQL and JDBC application for tracking warehouse stock, placing orders and reviewing revenue by category. It runs without application frameworks, using the JDK `HttpServer` to serve a vanilla HTML5, CSS3 and JavaScript dashboard and JDBC `PreparedStatement` calls to execute atomic order transactions.

## Architecture

The three application layers share plain Java models. The browser calls the REST API with `fetch()`.

```text
model → dao → service → api ↔ web/
```

| Package | Responsibility |
| --- | --- |
| `model` | Products, customers, orders, line items and revenue summaries. Monetary values use `BigDecimal`. |
| `dao` | Parameterized SQL, result mapping and the order transaction. |
| `service` | SKU lookup, filtering, search and valuation. Inventory writes invalidate the in-memory SKU index. |
| `api` | HTTP routing, input validation and JSON. Customer, order history and report queries go directly to their DAOs. |
| `web/` | Inventory ledger, order form and SQL reports. |

## Database

Four normalized tables connect each customer to their orders and each order to its products through `order_items`. Primary and foreign keys enforce these relationships. Each line item records the price at purchase, so changing a product’s price leaves past sales intact.

- **Indexes** cover unique product SKUs, product categories and `orders.customer_id`.
- **Low stock** comes from the `low_stock_products` view. It includes products at or below their reorder level, lowest quantity first.
- **Revenue** uses `JOIN` and `GROUP BY` to sum quantity × sale price and count distinct orders per category. Cancelled orders are excluded.

### What happens when two buyers request the last unit?

`OrderDAO.placeOrder` starts a transaction and locks the product row with `SELECT … FOR UPDATE`. The first buyer’s order, line item and stock decrement commit together. The second transaction then reads the updated stock. If there are too few units, JDBC rolls back and the API returns `409 Conflict` without creating an order.

## REST API

Send JSON request bodies with `Content-Type: application/json`. Successful creates return `201` with the new record’s `id`.

| Method | Endpoint | Description |
| --- | --- | --- |
| GET | `/api/products` | List products. Combine optional filters, e.g. `?q=nvme&category=Storage`. |
| POST | `/api/products` | Add a product with `sku`, `name`, `category`, `unitPrice`, `stockQty` and `reorderLevel`. |
| PUT | `/api/products/{id}/stock` | Set the new stock total with `{"stockQty": 25}`. |
| GET | `/api/customers` | List customers. |
| POST | `/api/customers` | Add a customer with `name`, `email` and `phone`. |
| GET | `/api/orders` | Return the 20 most recent orders with customer names and line items. |
| POST | `/api/orders` | Place an order with `customerId`, `productId` and a positive integer `quantity`. |
| GET | `/api/reports/low-stock` | List products that have reached their reorder level. |
| GET | `/api/reports/revenue` | Return revenue and distinct order counts by category. |

## Run locally

Use JDK 17+, a running MySQL 8.4 server and the MySQL command-line client. Download [MySQL Connector/J 9.3.0](https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/9.3.0/mysql-connector-j-9.3.0.jar) and place it in a new `lib/` directory at the project root. Run the following commands from that root.

### 1. Create and seed the database

```sh
mysql -u root -p < sql/schema.sql
```

In PowerShell, use `mysql -u root -p -e "source sql/schema.sql"`. The script creates `inventory_db` and seeds nine products, four customers and three orders.

### 2. Configure JDBC

```sh
cp db.properties.example db.properties
```

In PowerShell, use `Copy-Item db.properties.example db.properties`. Edit the local copy with your MySQL credentials. The environment variables `DB_URL`, `DB_USER` and `DB_PASSWORD` override the corresponding file settings.

### 3. Compile

```sh
javac --release 17 -cp "lib/*" -d out $(find src -name '*.java')
```

PowerShell

```powershell
javac --release 17 -cp "lib/*" -d out (Get-ChildItem src -Recurse -Filter *.java).FullName
```

### 4. Start the server

```sh
java -cp "out:lib/*" com.inventory.Main
```

On Windows, use `java -cp "out;lib/*" com.inventory.Main`. Open [http://localhost:8080](http://localhost:8080). Set `PORT` before startup to change the port.

## Author

Developed by Taha Saify Alam.
