-- Warehouse Inventory and Stock Movement System - Idempotent MySQL Schema (InnoDB)

CREATE TABLE IF NOT EXISTS categories (
    category_id BIGINT NOT NULL AUTO_INCREMENT,
    category_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (category_id),
    CONSTRAINT uk_categories_name UNIQUE (category_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS warehouses (
    warehouse_id BIGINT NOT NULL AUTO_INCREMENT,
    warehouse_name VARCHAR(150) NOT NULL,
    location VARCHAR(200) NOT NULL,
    capacity INT NOT NULL,
    PRIMARY KEY (warehouse_id),
    CONSTRAINT uk_warehouses_name UNIQUE (warehouse_name),
    CONSTRAINT chk_warehouses_capacity CHECK (capacity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS suppliers (
    supplier_id BIGINT NOT NULL AUTO_INCREMENT,
    supplier_name VARCHAR(150) NOT NULL,
    contact_person VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    email VARCHAR(150) NOT NULL,
    PRIMARY KEY (supplier_id),
    CONSTRAINT uk_suppliers_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS items (
    item_id BIGINT NOT NULL AUTO_INCREMENT,
    item_name VARCHAR(150) NOT NULL,
    category_id BIGINT NOT NULL,
    unit VARCHAR(50) NOT NULL,
    reorder_level INT NOT NULL,
    unit_price DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (item_id),
    CONSTRAINT uk_items_name UNIQUE (item_name),
    CONSTRAINT fk_items_category FOREIGN KEY (category_id) REFERENCES categories (category_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_items_reorder CHECK (reorder_level >= 0),
    CONSTRAINT chk_items_price CHECK (unit_price >= 0),
    INDEX idx_items_category_id (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS stock_receipts (
    receipt_id BIGINT NOT NULL AUTO_INCREMENT,
    item_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    unit_cost DECIMAL(12, 2) NOT NULL,
    receipt_date DATE NOT NULL,
    reference_no VARCHAR(50) NOT NULL,
    PRIMARY KEY (receipt_id),
    CONSTRAINT uk_stock_receipts_ref UNIQUE (reference_no),
    CONSTRAINT fk_receipts_item FOREIGN KEY (item_id) REFERENCES items (item_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_receipts_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (warehouse_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_receipts_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (supplier_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_receipts_qty CHECK (quantity > 0),
    CONSTRAINT chk_receipts_cost CHECK (unit_cost >= 0),
    INDEX idx_receipts_item_id (item_id),
    INDEX idx_receipts_warehouse_id (warehouse_id),
    INDEX idx_receipts_supplier_id (supplier_id),
    INDEX idx_receipts_date (receipt_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS stock_issues (
    issue_id BIGINT NOT NULL AUTO_INCREMENT,
    item_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    issue_date DATE NOT NULL,
    issued_to VARCHAR(150) NOT NULL,
    reference_no VARCHAR(50) NOT NULL,
    PRIMARY KEY (issue_id),
    CONSTRAINT uk_stock_issues_ref UNIQUE (reference_no),
    CONSTRAINT fk_issues_item FOREIGN KEY (item_id) REFERENCES items (item_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_issues_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (warehouse_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_issues_qty CHECK (quantity > 0),
    INDEX idx_issues_item_id (item_id),
    INDEX idx_issues_warehouse_id (warehouse_id),
    INDEX idx_issues_date (issue_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS stock_movements (
    movement_id BIGINT NOT NULL AUTO_INCREMENT,
    item_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    movement_type VARCHAR(20) NOT NULL,
    quantity INT NOT NULL,
    movement_date DATE NOT NULL,
    reference_no VARCHAR(50) NOT NULL,
    PRIMARY KEY (movement_id),
    CONSTRAINT fk_movements_item FOREIGN KEY (item_id) REFERENCES items (item_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_movements_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (warehouse_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_movements_type CHECK (movement_type IN ('RECEIPT', 'ISSUE')),
    CONSTRAINT chk_movements_qty CHECK (quantity > 0),
    INDEX idx_movements_item_id (item_id),
    INDEX idx_movements_warehouse_id (warehouse_id),
    INDEX idx_movements_date (movement_date),
    INDEX idx_movements_item_warehouse (item_id, warehouse_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS users (
    user_id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(150) NOT NULL,
    username VARCHAR(80) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    assigned_warehouse_id BIGINT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_assigned_warehouse FOREIGN KEY (assigned_warehouse_id) REFERENCES warehouses (warehouse_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'STOREKEEPER')),
    INDEX idx_users_role (role),
    INDEX idx_users_active (active),
    INDEX idx_users_assigned_warehouse (assigned_warehouse_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @col_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'assigned_warehouse_id'
);
SET @sql_col := IF(
    @col_exists = 0,
    'ALTER TABLE users ADD COLUMN assigned_warehouse_id BIGINT NULL, ADD INDEX idx_users_assigned_warehouse (assigned_warehouse_id), ADD CONSTRAINT fk_users_assigned_warehouse FOREIGN KEY (assigned_warehouse_id) REFERENCES warehouses (warehouse_id) ON UPDATE CASCADE ON DELETE RESTRICT',
    'SELECT 1'
);
PREPARE stmt_users_wh FROM @sql_col;
EXECUTE stmt_users_wh;
DEALLOCATE PREPARE stmt_users_wh;

CREATE TABLE IF NOT EXISTS warehouse_view_permissions (
    permission_id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    granted_by BIGINT NULL,
    granted_at DATETIME NOT NULL,
    PRIMARY KEY (permission_id),
    CONSTRAINT uk_wvp_user_warehouse UNIQUE (user_id, warehouse_id),
    CONSTRAINT fk_wvp_user FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_wvp_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (warehouse_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_wvp_granted_by FOREIGN KEY (granted_by) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    INDEX idx_wvp_user_id (user_id),
    INDEX idx_wvp_warehouse_id (warehouse_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    token_id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token VARCHAR(120) NOT NULL,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (token_id),
    CONSTRAINT uk_prt_token UNIQUE (token),
    CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users (user_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    INDEX idx_prt_user_id (user_id),
    INDEX idx_prt_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
