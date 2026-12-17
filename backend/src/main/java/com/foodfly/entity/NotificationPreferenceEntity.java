package com.foodfly.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Per-user notification category preferences.
 * Essential account and security notifications remain enabled.
 */
@Entity
@Table(name = "notification_preferences")
public class NotificationPreferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccountEntity user;

    @Column(name = "order_updates", nullable = false)
    private boolean orderUpdates = true;

    @Column(name = "payment_updates", nullable = false)
    private boolean paymentUpdates = true;

    @Column(name = "delivery_updates", nullable = false)
    private boolean deliveryUpdates = true;

    @Column(name = "promotional_offers", nullable = false)
    private boolean promotionalOffers = true;

    @Column(name = "account_alerts", nullable = false)
    private boolean accountAlerts = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void onSave() {
        this.accountAlerts = true;
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public UserAccountEntity getUser() {
        return user;
    }

    public void setUser(UserAccountEntity user) {
        this.user = user;
    }

    public boolean isOrderUpdates() {
        return orderUpdates;
    }

    public void setOrderUpdates(boolean orderUpdates) {
        this.orderUpdates = orderUpdates;
    }

    public boolean isPaymentUpdates() {
        return paymentUpdates;
    }

    public void setPaymentUpdates(boolean paymentUpdates) {
        this.paymentUpdates = paymentUpdates;
    }

    public boolean isDeliveryUpdates() {
        return deliveryUpdates;
    }

    public void setDeliveryUpdates(boolean deliveryUpdates) {
        this.deliveryUpdates = deliveryUpdates;
    }

    public boolean isPromotionalOffers() {
        return promotionalOffers;
    }

    public void setPromotionalOffers(boolean promotionalOffers) {
        this.promotionalOffers = promotionalOffers;
    }

    public boolean isAccountAlerts() {
        return accountAlerts;
    }

    public void setAccountAlerts(boolean accountAlerts) {
        this.accountAlerts = true;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
