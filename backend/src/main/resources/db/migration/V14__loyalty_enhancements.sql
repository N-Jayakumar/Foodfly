-- Phase 5 Loyalty Enhancements: tiers, expiry, redemption cap, and order redemption tracking
ALTER TABLE loyalty_config
    ADD COLUMN max_redeem_percent INT NOT NULL DEFAULT 25,
    ADD COLUMN points_expiry_days INT NOT NULL DEFAULT 90,
    ADD COLUMN silver_threshold INT NOT NULL DEFAULT 300,
    ADD COLUMN gold_threshold INT NOT NULL DEFAULT 1000,
    ADD COLUMN platinum_threshold INT NOT NULL DEFAULT 2500,
    ADD COLUMN silver_multiplier_pct INT NOT NULL DEFAULT 110,
    ADD COLUMN gold_multiplier_pct INT NOT NULL DEFAULT 125,
    ADD COLUMN platinum_multiplier_pct INT NOT NULL DEFAULT 150;

ALTER TABLE loyalty_transactions
    ADD COLUMN expires_at DATETIME(6) NULL,
    ADD COLUMN is_expired BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_loyalty_tx_expiry ON loyalty_transactions (transaction_type, is_expired, expires_at);

ALTER TABLE orders
    ADD COLUMN loyalty_points_redeemed INT NOT NULL DEFAULT 0,
    ADD COLUMN loyalty_discount_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00;
