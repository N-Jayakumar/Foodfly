-- Phase 11 Loyalty & Rewards System
CREATE TABLE loyalty_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    points_per_100_inr INT NOT NULL DEFAULT 10,
    redeem_value_paise_per_point INT NOT NULL DEFAULT 100,
    min_redeem_points INT NOT NULL DEFAULT 50,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_loyalty_config PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO loyalty_config (points_per_100_inr, redeem_value_paise_per_point, min_redeem_points, is_active)
VALUES (10, 100, 50, TRUE);

CREATE TABLE loyalty_accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    points_balance INT NOT NULL DEFAULT 0,
    lifetime_points INT NOT NULL DEFAULT 0,
    tier VARCHAR(24) NOT NULL DEFAULT 'BRONZE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_loyalty_accounts PRIMARY KEY (id),
    CONSTRAINT uq_loyalty_accounts_user UNIQUE (user_id),
    CONSTRAINT fk_loyalty_accounts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE loyalty_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    order_id BIGINT NULL,
    transaction_type VARCHAR(24) NOT NULL,
    points INT NOT NULL,
    description VARCHAR(255) NOT NULL,
    idempotency_key VARCHAR(80) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_loyalty_transactions PRIMARY KEY (id),
    CONSTRAINT uq_loyalty_tx_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_loyalty_tx_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_loyalty_tx_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE SET NULL,
    INDEX idx_loyalty_tx_user_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
