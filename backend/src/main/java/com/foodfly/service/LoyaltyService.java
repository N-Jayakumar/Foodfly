package com.foodfly.service;

import com.foodfly.entity.LoyaltyAccountEntity;
import com.foodfly.entity.LoyaltyConfigEntity;
import com.foodfly.entity.LoyaltyTransactionEntity;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.UserAccountRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Manages customer loyalty points, configurable membership tiers, checkout redemption,
 * expiry, refund/cancellation reversals, and admin ledger controls.
 */
@ApplicationScoped
public class LoyaltyService {

    public record LoyaltyConfigView(
        int pointsPer100Inr,
        int redeemValuePaisePerPoint,
        int minRedeemPoints,
        boolean active,
        int maxRedeemPercent,
        int pointsExpiryDays,
        int silverThreshold,
        int goldThreshold,
        int platinumThreshold,
        int silverMultiplierPct,
        int goldMultiplierPct,
        int platinumMultiplierPct
    ) {}

    public record UpdateLoyaltyConfigRequest(
        @Min(0) int pointsPer100Inr,
        @Min(1) int redeemValuePaisePerPoint,
        @Min(1) int minRedeemPoints,
        boolean active,
        @Min(1) @Max(100) Integer maxRedeemPercent,
        @Min(1) @Max(3650) Integer pointsExpiryDays,
        @Min(1) Integer silverThreshold,
        @Min(1) Integer goldThreshold,
        @Min(1) Integer platinumThreshold,
        @Min(100) @Max(500) Integer silverMultiplierPct,
        @Min(100) @Max(500) Integer goldMultiplierPct,
        @Min(100) @Max(500) Integer platinumMultiplierPct
    ) {}

    public record LoyaltyTransactionView(
        Long id,
        String orderNumber,
        String transactionType,
        int points,
        String description,
        Instant expiresAt,
        boolean expired,
        Instant createdAt
    ) {}

    public record CustomerRewardsSummary(
        int pointsBalance,
        int lifetimePoints,
        int totalEarned,
        int totalRedeemed,
        int expiringSoonPoints,
        String tier,
        String nextTier,
        int pointsToNextTier,
        int multiplierPct,
        BigDecimal pointsValueInr,
        LoyaltyConfigView config,
        List<LoyaltyTransactionView> transactions
    ) {}

    public record RedemptionCalculation(
        int availablePoints,
        int maxRedeemablePoints,
        int approvedPoints,
        BigDecimal discountAmount,
        String validationError
    ) {}

    public record AdminLoyaltyAccountView(
        Long userId,
        String fullName,
        String email,
        int pointsBalance,
        int lifetimePoints,
        String tier,
        Instant updatedAt
    ) {}

    public record AdminLoyaltyTransactionView(
        Long id,
        Long userId,
        String userEmail,
        String orderNumber,
        String transactionType,
        int points,
        String description,
        Instant createdAt
    ) {}

    public record AdjustPointsRequest(
        @NotNull Long userId,
        int pointsDelta,
        @NotBlank String reason
    ) {}

    @Inject
    EntityManager em;

    @Inject
    AuditService auditService;

    @Inject
    NotificationService notificationService;

    @Inject
    UserAccountRepository userAccountRepository;

    @Transactional
    public CustomerRewardsSummary getCustomerRewards(UserAccountEntity customer) {
        LoyaltyConfigEntity cfg = getOrCreateConfig();
        LoyaltyAccountEntity acct = getOrCreateAccount(customer, false);

        List<LoyaltyTransactionEntity> txs = em.createQuery(
            "SELECT t FROM LoyaltyTransactionEntity t LEFT JOIN FETCH t.order WHERE t.user.id = :uid ORDER BY t.createdAt DESC, t.id DESC",
            LoyaltyTransactionEntity.class
        )
            .setParameter("uid", customer.getId())
            .setMaxResults(50)
            .getResultList();

        int totalEarned = txs.stream()
            .filter(t -> "EARN".equals(t.getTransactionType()) && t.getPoints() > 0)
            .mapToInt(LoyaltyTransactionEntity::getPoints)
            .sum();
        int totalRedeemed = txs.stream()
            .filter(t -> "REDEEM".equals(t.getTransactionType()))
            .mapToInt(t -> Math.abs(t.getPoints()))
            .sum();

        Instant now = Instant.now();
        Instant soonCutoff = now.plus(14, ChronoUnit.DAYS);
        int expiringSoon = txs.stream()
            .filter(t -> "EARN".equals(t.getTransactionType())
                && !t.isExpired()
                && t.getExpiresAt() != null
                && t.getExpiresAt().isAfter(now)
                && !t.getExpiresAt().isAfter(soonCutoff))
            .mapToInt(LoyaltyTransactionEntity::getPoints)
            .sum();

        BigDecimal valueInr = BigDecimal.valueOf((long) acct.getPointsBalance() * cfg.getRedeemValuePaisePerPoint())
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        String tier = computeTier(acct.getLifetimePoints(), cfg);
        String nextTier = nextTierName(tier);
        int pointsToNext = pointsRemainingForNextTier(acct.getLifetimePoints(), tier, cfg);
        int multiplierPct = multiplierForTier(tier, cfg);

        return new CustomerRewardsSummary(
            acct.getPointsBalance(),
            acct.getLifetimePoints(),
            totalEarned,
            totalRedeemed,
            expiringSoon,
            tier,
            nextTier,
            pointsToNext,
            multiplierPct,
            valueInr,
            toConfigView(cfg),
            txs.stream()
                .map(t -> new LoyaltyTransactionView(
                    t.getId(),
                    t.getOrder() == null ? null : t.getOrder().getOrderNumber(),
                    t.getTransactionType(),
                    t.getPoints(),
                    t.getDescription(),
                    t.getExpiresAt(),
                    t.isExpired(),
                    t.getCreatedAt()
                ))
                .toList()
        );
    }

    @Transactional
    public RedemptionCalculation previewRedemption(
        UserAccountEntity customer,
        int requestedPoints,
        BigDecimal eligibleSubtotalAfterCoupon
    ) {
        LoyaltyConfigEntity cfg = getOrCreateConfig();
        LoyaltyAccountEntity acct = getOrCreateAccount(customer, false);
        int available = Math.max(0, acct.getPointsBalance());
        BigDecimal safeSubtotal = eligibleSubtotalAfterCoupon == null
            ? BigDecimal.ZERO
            : eligibleSubtotalAfterCoupon.max(BigDecimal.ZERO);

        if (!cfg.isActive() || safeSubtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return new RedemptionCalculation(
                available,
                0,
                0,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                requestedPoints > 0 ? "Loyalty rewards program is currently paused or subtotal is zero." : null
            );
        }

        BigDecimal maxDiscountInr = safeSubtotal
            .multiply(BigDecimal.valueOf(cfg.getMaxRedeemPercent()))
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.DOWN)
            .min(safeSubtotal);
        long maxDiscountPaise = maxDiscountInr.multiply(BigDecimal.valueOf(100)).longValue();
        int maxByCap = (int) (maxDiscountPaise / cfg.getRedeemValuePaisePerPoint());
        int maxRedeemable = Math.min(available, Math.max(0, maxByCap));

        if (requestedPoints <= 0) {
            return new RedemptionCalculation(
                available,
                maxRedeemable,
                0,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                null
            );
        }

        if (requestedPoints > available) {
            return new RedemptionCalculation(
                available,
                maxRedeemable,
                0,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                "Requested loyalty points (" + requestedPoints + ") exceed your available balance (" + available + ")."
            );
        }
        if (requestedPoints < cfg.getMinRedeemPoints()) {
            return new RedemptionCalculation(
                available,
                maxRedeemable,
                0,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                "Minimum " + cfg.getMinRedeemPoints() + " points required to redeem."
            );
        }
        if (requestedPoints > maxRedeemable) {
            return new RedemptionCalculation(
                available,
                maxRedeemable,
                0,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                "Maximum " + maxRedeemable + " points can be redeemed for this order (" + cfg.getMaxRedeemPercent() + "% cap)."
            );
        }

        BigDecimal discount = BigDecimal.valueOf((long) requestedPoints * cfg.getRedeemValuePaisePerPoint())
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
            .min(safeSubtotal);
        return new RedemptionCalculation(available, maxRedeemable, requestedPoints, discount, null);
    }

    @Transactional
    public BigDecimal redeemPointsForOrderIdempotent(
        UserAccountEntity customer,
        OrderEntity order,
        int pointsToRedeem,
        BigDecimal eligibleSubtotalAfterCoupon
    ) {
        if (pointsToRedeem <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        String idempKey = "REDEEM_ORDER_" + order.getId();
        if (txExists(idempKey)) {
            return order.getLoyaltyDiscountAmount();
        }

        LoyaltyConfigEntity cfg = getOrCreateConfig();
        LoyaltyAccountEntity acct = getOrCreateAccount(customer, true);
        RedemptionCalculation calc = previewRedemption(customer, pointsToRedeem, eligibleSubtotalAfterCoupon);
        if (calc.validationError() != null || calc.approvedPoints() <= 0 || acct.getPointsBalance() < pointsToRedeem) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                calc.validationError() != null ? calc.validationError() : "Insufficient loyalty points balance"
            );
        }

        acct.setPointsBalance(acct.getPointsBalance() - pointsToRedeem);
        em.persist(acct);

        LoyaltyTransactionEntity tx = new LoyaltyTransactionEntity();
        tx.setUser(customer);
        tx.setOrder(order);
        tx.setTransactionType("REDEEM");
        tx.setPoints(-pointsToRedeem);
        tx.setDescription("Redeemed on order " + order.getOrderNumber());
        tx.setIdempotencyKey(idempKey);
        em.persist(tx);

        order.setLoyaltyPointsRedeemed(pointsToRedeem);
        order.setLoyaltyDiscountAmount(calc.discountAmount());
        return calc.discountAmount();
    }

    @Transactional
    public void awardPointsForDeliveredOrder(OrderEntity order) {
        if (order == null
            || order.getOrderStatus() != OrderStatus.DELIVERED
            || !order.getPaymentStatus().isSettled()) {
            return;
        }
        LoyaltyConfigEntity cfg = getOrCreateConfig();
        if (!cfg.isActive() || cfg.getPointsPer100Inr() <= 0) {
            return;
        }

        String idempKey = "EARN_ORDER_" + order.getId();
        if (txExists(idempKey)) {
            return;
        }

        LoyaltyAccountEntity acct = getOrCreateAccount(order.getUser(), true);
        String tier = computeTier(acct.getLifetimePoints(), cfg);
        int multPct = multiplierForTier(tier, cfg);

        int basePoints = order.getTotalAmount()
            .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
            .intValue() * cfg.getPointsPer100Inr();
        int earned = (int) Math.floor((double) basePoints * multPct / 100.0);
        if (earned <= 0) {
            return;
        }

        acct.setPointsBalance(acct.getPointsBalance() + earned);
        acct.setLifetimePoints(acct.getLifetimePoints() + earned);
        acct.setTier(computeTier(acct.getLifetimePoints(), cfg));
        em.persist(acct);

        LoyaltyTransactionEntity tx = new LoyaltyTransactionEntity();
        tx.setUser(order.getUser());
        tx.setOrder(order);
        tx.setTransactionType("EARN");
        tx.setPoints(earned);
        tx.setDescription("Earned from delivered order " + order.getOrderNumber() + " (" + tier + " " + multPct + "%)");
        tx.setIdempotencyKey(idempKey);
        if (cfg.getPointsExpiryDays() > 0) {
            tx.setExpiresAt(Instant.now().plus(cfg.getPointsExpiryDays(), ChronoUnit.DAYS));
        }
        em.persist(tx);
    }

    @Transactional
    public void restoreRedeemedPointsForOrderIdempotent(OrderEntity order, String reason) {
        if (order == null || order.getLoyaltyPointsRedeemed() <= 0) {
            return;
        }
        String idempKey = "RESTORE_REDEEM_ORDER_" + order.getId();
        if (txExists(idempKey)) {
            return;
        }
        LoyaltyAccountEntity acct = getOrCreateAccount(order.getUser(), true);
        acct.setPointsBalance(acct.getPointsBalance() + order.getLoyaltyPointsRedeemed());
        em.persist(acct);

        LoyaltyTransactionEntity tx = new LoyaltyTransactionEntity();
        tx.setUser(order.getUser());
        tx.setOrder(order);
        tx.setTransactionType("RESTORE");
        tx.setPoints(order.getLoyaltyPointsRedeemed());
        tx.setDescription("Restored redeemed points for order " + order.getOrderNumber() + ": " + reason);
        tx.setIdempotencyKey(idempKey);
        em.persist(tx);
    }

    @Transactional
    public void reverseEarnedPointsForOrderIdempotent(
        OrderEntity order,
        BigDecimal refundRatio,
        String referenceSuffix,
        String reason
    ) {
        if (order == null) {
            return;
        }
        List<LoyaltyTransactionEntity> earnTxs = em.createQuery(
            "SELECT t FROM LoyaltyTransactionEntity t WHERE t.order.id = :oid AND t.transactionType = 'EARN'",
            LoyaltyTransactionEntity.class
        ).setParameter("oid", order.getId()).getResultList();
        if (earnTxs.isEmpty()) {
            return;
        }

        String idempKey = "REVERSE_EARN_ORDER_" + order.getId() + "_" + referenceSuffix;
        if (txExists(idempKey)) {
            return;
        }

        int earnedTotal = earnTxs.stream().mapToInt(LoyaltyTransactionEntity::getPoints).sum();
        BigDecimal safeRatio = refundRatio == null
            ? BigDecimal.ONE
            : refundRatio.max(BigDecimal.ZERO).min(BigDecimal.ONE);
        int toReverse = BigDecimal.valueOf(earnedTotal)
            .multiply(safeRatio)
            .setScale(0, RoundingMode.HALF_UP)
            .intValue();
        if (toReverse <= 0) {
            return;
        }

        LoyaltyConfigEntity cfg = getOrCreateConfig();
        LoyaltyAccountEntity acct = getOrCreateAccount(order.getUser(), true);
        int actualBalanceDeduction = Math.min(acct.getPointsBalance(), toReverse);
        acct.setPointsBalance(Math.max(0, acct.getPointsBalance() - actualBalanceDeduction));
        acct.setLifetimePoints(Math.max(0, acct.getLifetimePoints() - toReverse));
        acct.setTier(computeTier(acct.getLifetimePoints(), cfg));
        em.persist(acct);

        LoyaltyTransactionEntity tx = new LoyaltyTransactionEntity();
        tx.setUser(order.getUser());
        tx.setOrder(order);
        tx.setTransactionType("REVERSAL");
        tx.setPoints(-actualBalanceDeduction);
        tx.setDescription("Reversed earned points for order " + order.getOrderNumber() + ": " + reason);
        tx.setIdempotencyKey(idempKey);
        em.persist(tx);
    }

    @Transactional
    public int expireStalePoints() {
        Instant now = Instant.now();
        List<LoyaltyTransactionEntity> expiredRows = em.createQuery(
            "SELECT t FROM LoyaltyTransactionEntity t JOIN FETCH t.user WHERE t.transactionType = 'EARN' "
                + "AND t.expired = false AND t.expiresAt IS NOT NULL AND t.expiresAt <= :now",
            LoyaltyTransactionEntity.class
        ).setParameter("now", now).getResultList();

        int processed = 0;
        for (LoyaltyTransactionEntity earnTx : expiredRows) {
            String idempKey = "EXPIRE_TX_" + earnTx.getId();
            earnTx.setExpired(true);
            em.persist(earnTx);

            if (txExists(idempKey)) {
                continue;
            }
            LoyaltyAccountEntity acct = getOrCreateAccount(earnTx.getUser(), true);
            int deduct = Math.min(acct.getPointsBalance(), Math.max(0, earnTx.getPoints()));
            if (deduct > 0) {
                acct.setPointsBalance(acct.getPointsBalance() - deduct);
                em.persist(acct);

                LoyaltyTransactionEntity expTx = new LoyaltyTransactionEntity();
                expTx.setUser(earnTx.getUser());
                expTx.setOrder(earnTx.getOrder());
                expTx.setTransactionType("EXPIRE");
                expTx.setPoints(-deduct);
                expTx.setDescription("Expired unused points from ledger #" + earnTx.getId());
                expTx.setIdempotencyKey(idempKey);
                em.persist(expTx);

                notificationService.createAndPush(
                    earnTx.getUser(),
                    "LOYALTY_EXPIRED",
                    "Loyalty Points Expired",
                    deduct + " unused FoodFly reward point(s) expired per expiry policy.",
                    "LOYALTY",
                    String.valueOf(expTx.getId()),
                    idempKey
                );
            }
            processed++;
        }
        return processed;
    }

    @Transactional
    public LoyaltyConfigView getConfig() {
        return toConfigView(getOrCreateConfig());
    }

    @Transactional
    public LoyaltyConfigView updateConfig(
        UserAccountEntity admin,
        UpdateLoyaltyConfigRequest req,
        String ipAddress
    ) {
        LoyaltyConfigEntity cfg = getOrCreateConfig();
        int silver = req.silverThreshold() != null ? req.silverThreshold() : cfg.getSilverThreshold();
        int gold = req.goldThreshold() != null ? req.goldThreshold() : cfg.getGoldThreshold();
        int platinum = req.platinumThreshold() != null ? req.platinumThreshold() : cfg.getPlatinumThreshold();
        if (silver >= gold || gold >= platinum) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Tier thresholds must satisfy Bronze (0) < Silver < Gold < Platinum"
            );
        }

        cfg.setPointsPer100Inr(req.pointsPer100Inr());
        cfg.setRedeemValuePaisePerPoint(req.redeemValuePaisePerPoint());
        cfg.setMinRedeemPoints(req.minRedeemPoints());
        cfg.setActive(req.active());
        if (req.maxRedeemPercent() != null) cfg.setMaxRedeemPercent(req.maxRedeemPercent());
        if (req.pointsExpiryDays() != null) cfg.setPointsExpiryDays(req.pointsExpiryDays());
        cfg.setSilverThreshold(silver);
        cfg.setGoldThreshold(gold);
        cfg.setPlatinumThreshold(platinum);
        if (req.silverMultiplierPct() != null) cfg.setSilverMultiplierPct(req.silverMultiplierPct());
        if (req.goldMultiplierPct() != null) cfg.setGoldMultiplierPct(req.goldMultiplierPct());
        if (req.platinumMultiplierPct() != null) cfg.setPlatinumMultiplierPct(req.platinumMultiplierPct());
        em.persist(cfg);

        auditService.record(
            admin,
            "ADMIN",
            "LOYALTY_CONFIG_UPDATED",
            "LOYALTY_CONFIG",
            String.valueOf(cfg.getId()),
            ipAddress,
            "{\"pointsPer100Inr\":" + req.pointsPer100Inr() + ",\"active\":" + req.active() + "}"
        );
        return toConfigView(cfg);
    }

    @Transactional
    public List<AdminLoyaltyAccountView> listAllAccounts() {
        return em.createQuery(
            "SELECT a FROM LoyaltyAccountEntity a JOIN FETCH a.user ORDER BY a.pointsBalance DESC, a.updatedAt DESC",
            LoyaltyAccountEntity.class
        ).setMaxResults(100).getResultList().stream()
            .map(a -> new AdminLoyaltyAccountView(
                a.getUser().getId(),
                a.getUser().getEmail(),
                a.getUser().getEmail(),
                a.getPointsBalance(),
                a.getLifetimePoints(),
                a.getTier(),
                a.getUpdatedAt()
            ))
            .toList();
    }

    @Transactional
    public List<AdminLoyaltyTransactionView> listRecentTransactions() {
        return em.createQuery(
            "SELECT t FROM LoyaltyTransactionEntity t JOIN FETCH t.user LEFT JOIN FETCH t.order ORDER BY t.createdAt DESC, t.id DESC",
            LoyaltyTransactionEntity.class
        ).setMaxResults(100).getResultList().stream()
            .map(t -> new AdminLoyaltyTransactionView(
                t.getId(),
                t.getUser().getId(),
                t.getUser().getEmail(),
                t.getOrder() == null ? null : t.getOrder().getOrderNumber(),
                t.getTransactionType(),
                t.getPoints(),
                t.getDescription(),
                t.getCreatedAt()
            ))
            .toList();
    }

    @Transactional
    public AdminLoyaltyAccountView adjustCustomerPoints(
        UserAccountEntity admin,
        AdjustPointsRequest req,
        String ipAddress
    ) {
        if (req.pointsDelta() == 0) {
            throw new ApiException(Response.Status.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Points delta cannot be zero");
        }
        UserAccountEntity target = userAccountRepository.findByIdOptional(req.userId())
            .orElseThrow(() -> new ApiException(Response.Status.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND, "Customer not found"));

        LoyaltyConfigEntity cfg = getOrCreateConfig();
        LoyaltyAccountEntity acct = getOrCreateAccount(target, true);
        int nextBalance = acct.getPointsBalance() + req.pointsDelta();
        if (nextBalance < 0) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Adjustment would result in a negative balance (" + nextBalance + ")"
            );
        }

        acct.setPointsBalance(nextBalance);
        if (req.pointsDelta() > 0) {
            acct.setLifetimePoints(acct.getLifetimePoints() + req.pointsDelta());
        }
        acct.setTier(computeTier(acct.getLifetimePoints(), cfg));
        em.persist(acct);

        LoyaltyTransactionEntity tx = new LoyaltyTransactionEntity();
        tx.setUser(target);
        tx.setTransactionType("ADMIN_ADJUST");
        tx.setPoints(req.pointsDelta());
        tx.setDescription("Admin adjustment: " + req.reason().trim());
        tx.setIdempotencyKey("ADMIN_ADJ_" + UUID.randomUUID());
        em.persist(tx);

        auditService.record(
            admin,
            "ADMIN",
            "LOYALTY_MANUAL_ADJUSTMENT",
            "LOYALTY_ACCOUNT",
            String.valueOf(target.getId()),
            ipAddress,
            "{\"delta\":" + req.pointsDelta() + ",\"reason\":\"" + req.reason().trim().replace("\"", "'") + "\"}"
        );

        return new AdminLoyaltyAccountView(
            target.getId(),
            target.getEmail(),
            target.getEmail(),
            acct.getPointsBalance(),
            acct.getLifetimePoints(),
            acct.getTier(),
            acct.getUpdatedAt()
        );
    }

    private boolean txExists(String idempotencyKey) {
        Long count = em.createQuery(
            "SELECT COUNT(t) FROM LoyaltyTransactionEntity t WHERE t.idempotencyKey = :key",
            Long.class
        ).setParameter("key", idempotencyKey).getSingleResult();
        return count != null && count > 0;
    }

    private LoyaltyConfigEntity getOrCreateConfig() {
        List<LoyaltyConfigEntity> list = em.createQuery(
            "SELECT c FROM LoyaltyConfigEntity c ORDER BY c.id ASC",
            LoyaltyConfigEntity.class
        ).setMaxResults(1).getResultList();
        if (!list.isEmpty()) {
            return list.get(0);
        }
        LoyaltyConfigEntity cfg = new LoyaltyConfigEntity();
        em.persist(cfg);
        return cfg;
    }

    private LoyaltyAccountEntity getOrCreateAccount(UserAccountEntity user, boolean lockForWrite) {
        var q = em.createQuery(
            "SELECT a FROM LoyaltyAccountEntity a WHERE a.user.id = :uid",
            LoyaltyAccountEntity.class
        ).setParameter("uid", user.getId());
        if (lockForWrite) {
            q.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        }
        List<LoyaltyAccountEntity> list = q.getResultList();
        if (!list.isEmpty()) {
            return list.get(0);
        }
        LoyaltyAccountEntity acct = new LoyaltyAccountEntity();
        acct.setUser(user);
        acct.setPointsBalance(0);
        acct.setLifetimePoints(0);
        acct.setTier("BRONZE");
        em.persist(acct);
        return acct;
    }

    private static String computeTier(int lifetimePoints, LoyaltyConfigEntity cfg) {
        if (lifetimePoints >= cfg.getPlatinumThreshold()) return "PLATINUM";
        if (lifetimePoints >= cfg.getGoldThreshold()) return "GOLD";
        if (lifetimePoints >= cfg.getSilverThreshold()) return "SILVER";
        return "BRONZE";
    }

    private static String nextTierName(String currentTier) {
        return switch (currentTier) {
            case "BRONZE" -> "SILVER";
            case "SILVER" -> "GOLD";
            case "GOLD" -> "PLATINUM";
            default -> null;
        };
    }

    private static int pointsRemainingForNextTier(int lifetimePoints, String currentTier, LoyaltyConfigEntity cfg) {
        return switch (currentTier) {
            case "BRONZE" -> Math.max(0, cfg.getSilverThreshold() - lifetimePoints);
            case "SILVER" -> Math.max(0, cfg.getGoldThreshold() - lifetimePoints);
            case "GOLD" -> Math.max(0, cfg.getPlatinumThreshold() - lifetimePoints);
            default -> 0;
        };
    }

    private static int multiplierForTier(String tier, LoyaltyConfigEntity cfg) {
        return switch (tier) {
            case "PLATINUM" -> cfg.getPlatinumMultiplierPct();
            case "GOLD" -> cfg.getGoldMultiplierPct();
            case "SILVER" -> cfg.getSilverMultiplierPct();
            default -> 100;
        };
    }

    private static LoyaltyConfigView toConfigView(LoyaltyConfigEntity cfg) {
        return new LoyaltyConfigView(
            cfg.getPointsPer100Inr(),
            cfg.getRedeemValuePaisePerPoint(),
            cfg.getMinRedeemPoints(),
            cfg.isActive(),
            cfg.getMaxRedeemPercent(),
            cfg.getPointsExpiryDays(),
            cfg.getSilverThreshold(),
            cfg.getGoldThreshold(),
            cfg.getPlatinumThreshold(),
            cfg.getSilverMultiplierPct(),
            cfg.getGoldMultiplierPct(),
            cfg.getPlatinumMultiplierPct()
        );
    }
}
