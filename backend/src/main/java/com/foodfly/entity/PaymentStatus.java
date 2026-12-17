package com.foodfly.entity;

public enum PaymentStatus {
    CREATED,
    PENDING,
    AUTHORIZED,
    CAPTURED,
    PAID,
    FAILED,
    CANCELLED;

    /**
     * Returns true once payment has been captured by Razorpay or confirmed collected in cash (COD).
     */
    public boolean isSettled() {
        return this == CAPTURED || this == PAID;
    }
}
