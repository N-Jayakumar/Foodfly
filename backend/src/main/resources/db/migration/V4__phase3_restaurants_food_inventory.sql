-- ============================================================================
-- FoodFly Phase 3: Restaurant Management, Menu, Customizations & Inventory
-- Non-destructive additive migration preserving Phase 1 & Phase 2 tables.
-- ============================================================================

CREATE TABLE restaurants (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_user_id BIGINT NOT NULL,
    service_zone_id BIGINT NOT NULL,
    slug VARCHAR(140) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description TEXT NOT NULL,
    logo_url VARCHAR(512) NULL,
    cover_image_url VARCHAR(512) NULL,
    contact_phone VARCHAR(20) NOT NULL,
    contact_email VARCHAR(190) NOT NULL,
    address_line VARCHAR(255) NOT NULL,
    locality VARCHAR(120) NOT NULL,
    city VARCHAR(80) NOT NULL,
    state VARCHAR(80) NOT NULL,
    postal_code VARCHAR(16) NOT NULL,
    latitude DECIMAL(10, 7) NOT NULL,
    longitude DECIMAL(10, 7) NOT NULL,
    cuisine_categories VARCHAR(500) NOT NULL,
    opening_time TIME NOT NULL,
    closing_time TIME NOT NULL,
    estimated_prep_minutes INT NOT NULL,
    minimum_order_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    is_open BIT(1) NOT NULL DEFAULT b'1',
    is_active BIT(1) NOT NULL DEFAULT b'1',
    approval_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    verification_notes VARCHAR(500) NULL,
    rating_avg DECIMAL(3, 2) NOT NULL DEFAULT 0.00,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_restaurants PRIMARY KEY (id),
    CONSTRAINT uq_restaurants_slug UNIQUE (slug),
    CONSTRAINT fk_restaurants_owner FOREIGN KEY (owner_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_restaurants_zone FOREIGN KEY (service_zone_id) REFERENCES service_zones (id) ON DELETE RESTRICT,
    INDEX idx_restaurants_owner (owner_user_id),
    INDEX idx_restaurants_discovery (approval_status, is_active, is_open, city)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE restaurant_operating_hours (
    id BIGINT NOT NULL AUTO_INCREMENT,
    restaurant_id BIGINT NOT NULL,
    day_of_week TINYINT NOT NULL,
    open_time TIME NOT NULL,
    close_time TIME NOT NULL,
    is_closed BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_restaurant_operating_hours PRIMARY KEY (id),
    CONSTRAINT uq_rest_hours_day UNIQUE (restaurant_id, day_of_week),
    CONSTRAINT fk_rest_hours_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurants (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE food_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    restaurant_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    description VARCHAR(255) NULL,
    image_url VARCHAR(512) NULL,
    display_order INT NOT NULL DEFAULT 0,
    is_active BIT(1) NOT NULL DEFAULT b'1',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_food_categories PRIMARY KEY (id),
    CONSTRAINT uq_food_cat_rest_name UNIQUE (restaurant_id, name),
    CONSTRAINT fk_food_cat_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurants (id) ON DELETE RESTRICT,
    INDEX idx_food_cat_order (restaurant_id, display_order, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE food_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    restaurant_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    name VARCHAR(140) NOT NULL,
    description TEXT NOT NULL,
    image_url VARCHAR(512) NULL,
    price DECIMAL(12, 2) NOT NULL,
    discount_price DECIMAL(12, 2) NULL,
    dietary_type VARCHAR(20) NOT NULL,
    prep_time_minutes INT NOT NULL,
    is_available BIT(1) NOT NULL DEFAULT b'1',
    is_bestseller BIT(1) NOT NULL DEFAULT b'0',
    is_featured BIT(1) NOT NULL DEFAULT b'0',
    customization_enabled BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_food_items PRIMARY KEY (id),
    CONSTRAINT fk_food_items_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurants (id) ON DELETE RESTRICT,
    CONSTRAINT fk_food_items_category FOREIGN KEY (category_id) REFERENCES food_categories (id) ON DELETE RESTRICT,
    INDEX idx_food_items_rest_avail (restaurant_id, is_available),
    INDEX idx_food_items_cat (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE food_customization_groups (
    id BIGINT NOT NULL AUTO_INCREMENT,
    food_item_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    is_required BIT(1) NOT NULL DEFAULT b'0',
    min_selections INT NOT NULL DEFAULT 0,
    max_selections INT NOT NULL DEFAULT 1,
    display_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_food_customization_groups PRIMARY KEY (id),
    CONSTRAINT fk_cust_grp_food FOREIGN KEY (food_item_id) REFERENCES food_items (id) ON DELETE CASCADE,
    INDEX idx_cust_grp_item (food_item_id, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE food_customization_options (
    id BIGINT NOT NULL AUTO_INCREMENT,
    group_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    additional_price DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    is_default BIT(1) NOT NULL DEFAULT b'0',
    is_available BIT(1) NOT NULL DEFAULT b'1',
    display_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_food_customization_options PRIMARY KEY (id),
    CONSTRAINT uq_cust_opt_group_name UNIQUE (group_id, name),
    CONSTRAINT fk_cust_opt_group FOREIGN KEY (group_id) REFERENCES food_customization_groups (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE inventory_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    food_item_id BIGINT NOT NULL,
    stock_quantity INT NOT NULL DEFAULT 0,
    reserved_quantity INT NOT NULL DEFAULT 0,
    low_stock_threshold INT NOT NULL DEFAULT 5,
    track_inventory BIT(1) NOT NULL DEFAULT b'1',
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_inventory_items PRIMARY KEY (id),
    CONSTRAINT uq_inventory_food_item UNIQUE (food_item_id),
    CONSTRAINT fk_inventory_food_item FOREIGN KEY (food_item_id) REFERENCES food_items (id) ON DELETE CASCADE,
    INDEX idx_inventory_low_stock (track_inventory, stock_quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE inventory_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    inventory_item_id BIGINT NOT NULL,
    food_item_id BIGINT NOT NULL,
    actor_user_id BIGINT NULL,
    change_type VARCHAR(32) NOT NULL,
    quantity_delta INT NOT NULL,
    previous_quantity INT NOT NULL,
    new_quantity INT NOT NULL,
    idempotency_key VARCHAR(80) NULL,
    reference_id VARCHAR(64) NULL,
    notes VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_inventory_history PRIMARY KEY (id),
    CONSTRAINT uq_inventory_history_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_inv_hist_item FOREIGN KEY (inventory_item_id) REFERENCES inventory_items (id) ON DELETE CASCADE,
    CONSTRAINT fk_inv_hist_food FOREIGN KEY (food_item_id) REFERENCES food_items (id) ON DELETE CASCADE,
    CONSTRAINT fk_inv_hist_actor FOREIGN KEY (actor_user_id) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_inv_hist_food_created (food_item_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
