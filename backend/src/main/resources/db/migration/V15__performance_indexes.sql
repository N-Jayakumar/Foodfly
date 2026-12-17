-- Phase 7 Performance Indexes
CREATE INDEX idx_food_items_discovery_flags
    ON food_items (is_available, dietary_type, is_bestseller, is_featured);

CREATE INDEX idx_orders_status_created
    ON orders (order_status, created_at);
