package com.foodfly.entity;

/**
 * Categorizes stock mutations recorded in inventory_history.
 */
public enum InventoryChangeType {
    INITIAL_STOCK,
    MANUAL_ADJUSTMENT,
    RESTOCK,
    ORDER_DEDUCTION,
    ORDER_RELEASE
}
