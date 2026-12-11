-- Durable, idempotent ledger for offline point-of-sale sales and stock movements.
-- The API also creates this table on first use to simplify deployment.
CREATE TABLE IF NOT EXISTS pos_events (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(96) NOT NULL,
    event_type VARCHAR(16) NOT NULL,
    vendor_id INT NOT NULL,
    shop_id INT NOT NULL,
    product_id INT NULL,
    product_name VARCHAR(255) NOT NULL,
    quantity INT UNSIGNED NOT NULL,
    unit_price INT UNSIGNED NOT NULL DEFAULT 0,
    customer_name VARCHAR(255) NULL,
    payment_method VARCHAR(24) NOT NULL DEFAULT 'cash',
    stock_direction VARCHAR(8) NOT NULL DEFAULT 'in',
    receipt_number VARCHAR(64) NULL,
    occurred_at DATETIME NOT NULL,
    stock_conflict TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_pos_event_id (event_id),
    KEY idx_pos_vendor_time (vendor_id, occurred_at),
    KEY idx_pos_shop_product (shop_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
