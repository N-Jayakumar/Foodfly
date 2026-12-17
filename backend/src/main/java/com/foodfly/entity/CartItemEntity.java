package com.foodfly.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Line item inside a customer cart deduplicated by food item and canonical selection signature.
 */
@Entity
@Table(
    name = "cart_items",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_cart_item_food_sig",
        columnNames = {"cart_id", "food_item_id", "selection_signature"}
    )
)
public class CartItemEntity extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private CartEntity cart;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_item_id", nullable = false)
    private FoodItemEntity foodItem;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "selection_signature", nullable = false, length = 500)
    private String selectionSignature = "";

    public Long getId() {
        return id;
    }

    public CartEntity getCart() {
        return cart;
    }

    public void setCart(CartEntity cart) {
        this.cart = cart;
    }

    public FoodItemEntity getFoodItem() {
        return foodItem;
    }

    public void setFoodItem(FoodItemEntity foodItem) {
        this.foodItem = foodItem;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getSelectionSignature() {
        return selectionSignature;
    }

    public void setSelectionSignature(String selectionSignature) {
        this.selectionSignature = selectionSignature == null ? "" : selectionSignature;
    }
}
