-- Phase 4 COD Integration: add payment_method to orders and payments, plus COD collection tracking
ALTER TABLE orders
    ADD COLUMN payment_method VARCHAR(24) NOT NULL DEFAULT 'RAZORPAY' AFTER payment_status;

CREATE INDEX idx_orders_payment_method_status ON orders (payment_method, payment_status);

ALTER TABLE payments
    ADD COLUMN payment_method VARCHAR(24) NOT NULL DEFAULT 'RAZORPAY' AFTER gateway,
    ADD COLUMN cod_collected_at DATETIME(6) NULL AFTER verified_at,
    ADD COLUMN cod_collected_by_user_id BIGINT NULL AFTER cod_collected_at;
