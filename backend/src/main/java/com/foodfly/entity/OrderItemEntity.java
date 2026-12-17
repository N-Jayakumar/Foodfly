package com.foodfly.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable line-item snapshot preserving dish name and unit prices at order creation time.
 */
@Entity
@Table(name = "order_items")
public class OrderItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_item_id", nullable = false)
    private FoodItemEntity foodItem;

    @Column(name = "food_name_snapshot", nullable = false, length = 140)
    private String foodNameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "dietary_type_snapshot", nullable = false, length = 20)
    private DietaryType dietaryTypeSnapshot;

    @Column(name = "unit_base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitBasePrice;

    @Column(name = "unit_customization_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitCustomizationPrice = BigDecimal.ZERO;

    @Column(name = "unit_final_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitFinalPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public OrderEntity getOrder() {
        return order;
    }

    public void setOrder(OrderEntity order) {
        this.order = order;
    }

    public FoodItemEntity getFoodItem() {
        return foodItem;
    }

    public void setFoodItem(FoodItemEntity foodItem) {
        this.foodItem = foodItem;
    }

    public String getFoodNameSnapshot() {
        return foodNameSnapshot;
    }

    public void setFoodNameSnapshot(String foodNameSnapshot) {
        this.foodNameSnapshot = foodNameSnapshot;
    }

    public DietaryType getDietaryTypeSnapshot() {
        return dietaryTypeSnapshot;
    }

    public void setDietaryTypeSnapshot(DietaryType dietaryTypeSnapshot) {
        this.dietaryTypeSnapshot = dietaryTypeSnapshot;
    }

    public BigDecimal getUnitBasePrice() {
        return unitBasePrice;
    }

    public void setUnitBasePrice(BigDecimal unitBasePrice) {
        this.unitBasePrice = unitBasePrice;
    }

    public BigDecimal getUnitCustomizationPrice() {
        return unitCustomizationPrice;
    }

    public void setUnitCustomizationPrice(BigDecimal unitCustomizationPrice) {
        this.unitCustomizationPrice = unitCustomizationPrice;
    }

    public BigDecimal getUnitFinalPrice() {
        return unitFinalPrice;
    }

    public void setUnitFinalPrice(BigDecimal unitFinalPrice) {
        this.unitFinalPrice = unitFinalPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
