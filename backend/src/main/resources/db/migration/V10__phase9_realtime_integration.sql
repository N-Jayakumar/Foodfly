-- Phase 9: Real-Time GPS Tracking, Smart Assignment Logs, Notifications & Scheduled Orders

CREATE TABLE delivery_partner_locations (
    partner_user_id BIGINT NOT NULL,
    assignment_id BIGINT NULL,
    latitude DECIMAL(10, 7) NOT NULL,
    longitude DECIMAL(10, 7) NOT NULL,
    accuracy_meters DECIMAL(8, 2) NULL,
    active_tracking BOOLEAN NOT NULL DEFAULT FALSE,
    recorded_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (partner_user_id),
    CONSTRAINT fk_dp_location_partner FOREIGN KEY (partner_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_dp_location_assignment FOREIGN KEY (assignment_id) REFERENCES delivery_assignments(id) ON DELETE SET NULL,
    INDEX idx_dp_location_assignment (assignment_id, active_tracking)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE delivery_assignment_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    assignment_id BIGINT NULL,
    candidate_partner_id BIGINT NULL,
    decision VARCHAR(32) NOT NULL,
    score DECIMAL(10, 4) NULL,
    distance_km DECIMAL(8, 3) NULL,
    reason VARCHAR(500) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_assign_log_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_assign_log_assignment FOREIGN KEY (assignment_id) REFERENCES delivery_assignments(id) ON DELETE SET NULL,
    CONSTRAINT fk_assign_log_partner FOREIGN KEY (candidate_partner_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_assign_log_order_created (order_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    title VARCHAR(160) NOT NULL,
    message VARCHAR(600) NOT NULL,
    resource_type VARCHAR(40) NULL,
    resource_id VARCHAR(64) NULL,
    dedup_key VARCHAR(160) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_notifications_dedup UNIQUE (dedup_key),
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_notifications_recipient_read (recipient_user_id, is_read, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE scheduled_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    customer_user_id BIGINT NOT NULL,
    restaurant_id BIGINT NOT NULL,
    address_id BIGINT NOT NULL,
    scheduled_for TIMESTAMP(6) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'SCHEDULED',
    items_json TEXT NOT NULL,
    coupon_code VARCHAR(40) NULL,
    customer_instructions VARCHAR(500) NULL,
    executed_order_id BIGINT NULL,
    failure_reason VARCHAR(500) NULL,
    processed_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_sched_customer FOREIGN KEY (customer_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_sched_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurants(id) ON DELETE RESTRICT,
    CONSTRAINT fk_sched_address FOREIGN KEY (address_id) REFERENCES addresses(id) ON DELETE RESTRICT,
    CONSTRAINT fk_sched_order FOREIGN KEY (executed_order_id) REFERENCES orders(id) ON DELETE SET NULL,
    INDEX idx_sched_status_for (status, scheduled_for)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
