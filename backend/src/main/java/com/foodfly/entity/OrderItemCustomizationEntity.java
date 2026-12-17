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
import java.math.BigDecimal;

/**
 * Immutable snapshot of a selected customization option for an order line item.
 */
@Entity
@Table(name = "order_item_customizations")
public class OrderItemCustomizationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItemEntity orderItem;

    @Column(name = "option_id", nullable = false)
    private Long optionId;

    @Column(name = "group_name_snapshot", nullable = false, length = 80)
    private String groupNameSnapshot;

    @Column(name = "option_name_snapshot", nullable = false, length = 80)
    private String optionNameSnapshot;

    @Column(name = "additional_price_snapshot", nullable = false, precision = 12, scale = 2)
    private BigDecimal additionalPriceSnapshot;

    public Long getId() {
        return id;
    }

    public OrderItemEntity getOrderItem() {
        return orderItem;
    }

    public void setOrderItem(OrderItemEntity orderItem) {
        this.orderItem = orderItem;
    }

    public Long getOptionId() {
        return optionId;
    }

    public void setOptionId(Long optionId) {
        this.optionId = optionId;
    }

    public String getGroupNameSnapshot() {
        return groupNameSnapshot;
    }

    public void setGroupNameSnapshot(String groupNameSnapshot) {
        this.groupNameSnapshot = groupNameSnapshot;
    }

    public String getOptionNameSnapshot() {
        return optionNameSnapshot;
    }

    public void setOptionNameSnapshot(String optionNameSnapshot) {
        this.optionNameSnapshot = optionNameSnapshot;
    }

    public BigDecimal getAdditionalPriceSnapshot() {
        return additionalPriceSnapshot;
    }

    public void setAdditionalPriceSnapshot(BigDecimal additionalPriceSnapshot) {
        this.additionalPriceSnapshot = additionalPriceSnapshot;
    }
}
