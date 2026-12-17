-- ============================================================================
-- FoodFly Phase 4: Customer Wishlist & Discovery Support
-- Non-destructive additive migration preserving all Phase 1-3 tables and data.
-- ============================================================================

CREATE TABLE customer_wishlist_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    food_item_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_customer_wishlist_items PRIMARY KEY (id),
    CONSTRAINT uq_wishlist_user_food UNIQUE (user_id, food_item_id),
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_wishlist_food FOREIGN KEY (food_item_id) REFERENCES food_items (id) ON DELETE CASCADE,
    INDEX idx_wishlist_user_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
