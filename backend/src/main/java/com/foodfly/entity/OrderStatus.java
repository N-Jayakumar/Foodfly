package com.foodfly.entity;

public enum OrderStatus {
    PAYMENT_PENDING,
    PLACED,
    CONFIRMED,
    ACCEPTED,
    PREPARING,
    READY_FOR_PICKUP,
    OUT_FOR_DELIVERY,
    DELIVERED,
    PAYMENT_FAILED,
    CANCELLED,
    REJECTED
}
