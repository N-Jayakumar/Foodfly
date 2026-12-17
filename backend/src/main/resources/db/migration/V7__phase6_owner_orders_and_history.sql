ALTER TABLE orders
    ADD COLUMN customer_instructions VARCHAR(500) NULL,
    ADD COLUMN accepted_at TIMESTAMP NULL,
    ADD COLUMN preparing_at TIMESTAMP NULL,
    ADD COLUMN ready_at TIMESTAMP NULL,
    ADD COLUMN cancelled_at TIMESTAMP NULL,
    ADD COLUMN rejection_reason VARCHAR(500) NULL;

CREATE TABLE order_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(32) NULL,
    to_status VARCHAR(32) NOT NULL,
    changed_by_user_id BIGINT NULL,
    actor_role VARCHAR(32) NOT NULL,
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_osh_order_created (order_id, created_at),
    CONSTRAINT fk_osh_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_osh_user FOREIGN KEY (changed_by_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
