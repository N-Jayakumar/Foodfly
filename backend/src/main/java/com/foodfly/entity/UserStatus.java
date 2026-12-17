package com.foodfly.entity;

/**
 * Lifecycle state of a FoodFly user account (workflows implemented in Phase 2).
 */
public enum UserStatus {
    PENDING_VERIFICATION,
    PENDING_APPROVAL,
    ACTIVE,
    REJECTED,
    SUSPENDED,
    DEACTIVATED
}
