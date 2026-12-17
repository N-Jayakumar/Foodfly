package com.foodfly.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "loyalty_config")
public class LoyaltyConfigEntity extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "points_per_100_inr", nullable = false)
    private int pointsPer100Inr = 10;

    @Column(name = "redeem_value_paise_per_point", nullable = false)
    private int redeemValuePaisePerPoint = 100;

    @Column(name = "min_redeem_points", nullable = false)
    private int minRedeemPoints = 50;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "max_redeem_percent", nullable = false)
    private int maxRedeemPercent = 25;

    @Column(name = "points_expiry_days", nullable = false)
    private int pointsExpiryDays = 90;

    @Column(name = "silver_threshold", nullable = false)
    private int silverThreshold = 300;

    @Column(name = "gold_threshold", nullable = false)
    private int goldThreshold = 1000;

    @Column(name = "platinum_threshold", nullable = false)
    private int platinumThreshold = 2500;

    @Column(name = "silver_multiplier_pct", nullable = false)
    private int silverMultiplierPct = 110;

    @Column(name = "gold_multiplier_pct", nullable = false)
    private int goldMultiplierPct = 125;

    @Column(name = "platinum_multiplier_pct", nullable = false)
    private int platinumMultiplierPct = 150;

    public Long getId() {
        return id;
    }

    public int getPointsPer100Inr() {
        return pointsPer100Inr;
    }

    public void setPointsPer100Inr(int pointsPer100Inr) {
        this.pointsPer100Inr = pointsPer100Inr;
    }

    public int getRedeemValuePaisePerPoint() {
        return redeemValuePaisePerPoint;
    }

    public void setRedeemValuePaisePerPoint(int redeemValuePaisePerPoint) {
        this.redeemValuePaisePerPoint = redeemValuePaisePerPoint;
    }

    public int getMinRedeemPoints() {
        return minRedeemPoints;
    }

    public void setMinRedeemPoints(int minRedeemPoints) {
        this.minRedeemPoints = minRedeemPoints;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getMaxRedeemPercent() {
        return maxRedeemPercent;
    }

    public void setMaxRedeemPercent(int maxRedeemPercent) {
        this.maxRedeemPercent = maxRedeemPercent;
    }

    public int getPointsExpiryDays() {
        return pointsExpiryDays;
    }

    public void setPointsExpiryDays(int pointsExpiryDays) {
        this.pointsExpiryDays = pointsExpiryDays;
    }

    public int getSilverThreshold() {
        return silverThreshold;
    }

    public void setSilverThreshold(int silverThreshold) {
        this.silverThreshold = silverThreshold;
    }

    public int getGoldThreshold() {
        return goldThreshold;
    }

    public void setGoldThreshold(int goldThreshold) {
        this.goldThreshold = goldThreshold;
    }

    public int getPlatinumThreshold() {
        return platinumThreshold;
    }

    public void setPlatinumThreshold(int platinumThreshold) {
        this.platinumThreshold = platinumThreshold;
    }

    public int getSilverMultiplierPct() {
        return silverMultiplierPct;
    }

    public void setSilverMultiplierPct(int silverMultiplierPct) {
        this.silverMultiplierPct = silverMultiplierPct;
    }

    public int getGoldMultiplierPct() {
        return goldMultiplierPct;
    }

    public void setGoldMultiplierPct(int goldMultiplierPct) {
        this.goldMultiplierPct = goldMultiplierPct;
    }

    public int getPlatinumMultiplierPct() {
        return platinumMultiplierPct;
    }

    public void setPlatinumMultiplierPct(int platinumMultiplierPct) {
        this.platinumMultiplierPct = platinumMultiplierPct;
    }
}
