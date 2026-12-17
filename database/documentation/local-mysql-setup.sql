-- ============================================================================
-- FoodFly Local MySQL 8.0 Setup Script
-- Run this once as a MySQL privileged user (e.g., root) to initialize the
-- development and test schemas and create a dedicated least-privilege user.
-- Replace 'CHANGE_ME_LOCAL_DEV_PASSWORD' before running.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS foodfly_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS foodfly_test
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'foodfly_app'@'localhost'
    IDENTIFIED BY 'CHANGE_ME_LOCAL_DEV_PASSWORD';

CREATE USER IF NOT EXISTS 'foodfly_app'@'127.0.0.1'
    IDENTIFIED BY 'CHANGE_ME_LOCAL_DEV_PASSWORD';

GRANT ALL PRIVILEGES ON foodfly_db.* TO 'foodfly_app'@'localhost';
GRANT ALL PRIVILEGES ON foodfly_db.* TO 'foodfly_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON foodfly_test.* TO 'foodfly_app'@'localhost';
GRANT ALL PRIVILEGES ON foodfly_test.* TO 'foodfly_app'@'127.0.0.1';

FLUSH PRIVILEGES;
