ALTER TABLE orders
    ADD COLUMN picked_up_at TIMESTAMP NULL,
    ADD COLUMN delivered_at TIMESTAMP NULL;

CREATE TABLE delivery_partner_availability (
    user_id BIGINT NOT NULL,
    availability_status VARCHAR(20) NOT NULL DEFAULT 'OFFLINE',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_dpa_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE delivery_assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    delivery_partner_user_id BIGINT NULL,
    status VARCHAR(24) NOT NULL,
    estimated_payout_amount DECIMAL(12, 2) NOT NULL DEFAULT 35.00,
    estimated_minutes INT NOT NULL DEFAULT 30,
    expires_at TIMESTAMP NULL,
    accepted_at TIMESTAMP NULL,
    picked_up_at TIMESTAMP NULL,
    delivered_at TIMESTAMP NULL,
    cancelled_at TIMESTAMP NULL,
    failure_reason VARCHAR(500) NULL,
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_da_order (order_id),
    KEY idx_da_partner_status (delivery_partner_user_id, status),
    CONSTRAINT fk_da_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_da_partner FOREIGN KEY (delivery_partner_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE delivery_earnings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    delivery_partner_user_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    payout_amount DECIMAL(12, 2) NOT NULL,
    earned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_de_order (order_id),
    UNIQUE KEY uq_de_assignment (assignment_id),
    KEY idx_de_partner_earned (delivery_partner_user_id, earned_at),
    CONSTRAINT fk_de_partner FOREIGN KEY (delivery_partner_user_id) REFERENCES users (id),
    CONSTRAINT fk_de_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_de_assignment FOREIGN KEY (assignment_id) REFERENCES delivery_assignments (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
