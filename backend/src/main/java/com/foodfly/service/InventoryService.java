package com.foodfly.service;

import com.foodfly.dto.InventoryAdjustRequest;
import com.foodfly.dto.InventoryAdjustRequest.InventoryDeductionRequest;
import com.foodfly.dto.InventoryAdjustRequest.InventoryHistoryResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryItemResponse;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryChangeType;
import com.foodfly.entity.InventoryHistoryEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryHistoryRepository;
import com.foodfly.repository.InventoryItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.util.List;

/**
 * Manages live food stock quantities, low-stock alerts, history, and idempotent order deductions.
 */
@ApplicationScoped
public class InventoryService {

    @Inject
    RestaurantService restaurantService;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    InventoryHistoryRepository inventoryHistoryRepository;

    @Inject
    com.foodfly.repository.UserAccountRepository userAccountRepository;

    @Inject
    EntityManager entityManager;

    public List<InventoryItemResponse> listRestaurantInventory(UserAccountEntity owner, Long restaurantId) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        return inventoryItemRepository.findByRestaurantId(restaurantId).stream()
            .map(RestaurantMapper::toInventoryItemResponse)
            .toList();
    }

    public List<InventoryItemResponse> listLowStockAlerts(UserAccountEntity owner, Long restaurantId) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        return inventoryItemRepository.findLowStockByRestaurantId(restaurantId).stream()
            .map(RestaurantMapper::toInventoryItemResponse)
            .toList();
    }

    public List<InventoryHistoryResponse> listInventoryHistory(
        UserAccountEntity owner,
        Long restaurantId,
        int page,
        int size
    ) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        return inventoryHistoryRepository.findByRestaurantId(restaurantId, page, size).stream()
            .map(RestaurantMapper::toInventoryHistoryResponse)
            .toList();
    }

    @Transactional
    public InventoryItemResponse adjustStock(
        UserAccountEntity owner,
        Long restaurantId,
        Long foodId,
        InventoryAdjustRequest request
    ) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));
        if (!food.getRestaurant().getId().equals(restaurantId)) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "Food item does not belong to this restaurant"
            );
        }

        InventoryItemEntity inventory = inventoryItemRepository
            .find("foodItem.id", food.getId())
            .withLock(LockModeType.PESSIMISTIC_WRITE)
            .firstResultOptional()
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Inventory record not found for food item"
            ));

        int prevQty = inventory.getStockQuantity();
        int nextQty = prevQty + request.quantityDelta();
        if (nextQty < 0) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Stock quantity cannot drop below zero (current: " + prevQty + ")"
            );
        }
        if (nextQty < inventory.getReservedQuantity()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Stock quantity cannot drop below reserved quantity (" + inventory.getReservedQuantity() + ")"
            );
        }

        if (request.lowStockThreshold() != null) {
            inventory.setLowStockThreshold(request.lowStockThreshold());
        }
        if (request.trackInventory() != null) {
            inventory.setTrackInventory(request.trackInventory());
        }

        inventory.setStockQuantity(nextQty);
        inventoryItemRepository.persist(inventory);

        if (inventory.isOutOfStock()) {
            food.setAvailable(false);
            foodItemRepository.persist(food);
        } else if (nextQty > 0 && prevQty == 0 && !food.isAvailable()) {
            food.setAvailable(true);
            foodItemRepository.persist(food);
        }

        if (request.quantityDelta() != 0) {
            InventoryChangeType changeType = request.changeType() != null
                ? request.changeType()
                : (request.quantityDelta() > 0 ? InventoryChangeType.RESTOCK : InventoryChangeType.MANUAL_ADJUSTMENT);

            UserAccountEntity managedActor = owner != null && owner.getId() != null
                ? userAccountRepository.findById(owner.getId())
                : null;
            InventoryHistoryEntity history = new InventoryHistoryEntity();
            history.setInventoryItem(inventory);
            history.setFoodItem(food);
            history.setActorUser(managedActor);
            history.setChangeType(changeType);
            history.setQuantityDelta(request.quantityDelta());
            history.setPreviousQuantity(prevQty);
            history.setNewQuantity(nextQty);
            history.setNotes(request.notes() != null ? request.notes().trim() : null);
            inventoryHistoryRepository.persist(history);
        }

        return RestaurantMapper.toInventoryItemResponse(inventory);
    }

    /**
     * Idempotent stock deduction prepared for Phase 5 order checkout.
     * Prevents deducting stock multiple times for the same idempotencyKey.
     */
    @Transactional
    public InventoryItemResponse deductStockIdempotent(
        UserAccountEntity actor,
        Long foodId,
        InventoryDeductionRequest request
    ) {
        String key = request.idempotencyKey().trim();
        var existing = inventoryHistoryRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            InventoryItemEntity currentInv = existing.get().getInventoryItem();
            return RestaurantMapper.toInventoryItemResponse(currentInv);
        }

        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));

        InventoryItemEntity inventory = inventoryItemRepository.findByFoodItemId(food.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Inventory record not found"
            ));

        if (!food.isAvailable() || !food.getCategory().isActive()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Food item '" + food.getName() + "' is unavailable and cannot be ordered"
            );
        }

        int prevQty = inventory.getStockQuantity();
        if (inventory.isTrackInventory() && inventory.getAvailableQuantity() < request.quantity()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Insufficient stock for '" + food.getName() + "' (available: " + inventory.getAvailableQuantity() + ")"
            );
        }

        int nextQty = inventory.isTrackInventory() ? prevQty - request.quantity() : prevQty;
        if (inventory.isTrackInventory()) {
            inventory.setStockQuantity(nextQty);
            inventoryItemRepository.persist(inventory);
            if (inventory.isOutOfStock()) {
                food.setAvailable(false);
                foodItemRepository.persist(food);
            }
        }

        UserAccountEntity managedActor = actor != null && actor.getId() != null
            ? userAccountRepository.findById(actor.getId())
            : null;
        InventoryHistoryEntity history = new InventoryHistoryEntity();
        history.setInventoryItem(inventory);
        history.setFoodItem(food);
        history.setActorUser(managedActor);
        history.setChangeType(InventoryChangeType.ORDER_DEDUCTION);
        history.setQuantityDelta(inventory.isTrackInventory() ? -request.quantity() : 0);
        history.setPreviousQuantity(prevQty);
        history.setNewQuantity(nextQty);
        history.setIdempotencyKey(key);
        history.setReferenceId(request.referenceId());
        history.setNotes("Order stock deduction");
        inventoryHistoryRepository.persist(history);

        return RestaurantMapper.toInventoryItemResponse(inventory);
    }

    /**
     * Reserves stock using a pessimistic row lock when initiating checkout payment.
     */
    @Transactional
    public void reserveStockForCheckout(Long foodId, int quantity) {
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));
        if (!food.isAvailable() || !food.getCategory().isActive()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Food item '" + food.getName() + "' is currently unavailable"
            );
        }

        InventoryItemEntity inventory = lockInventoryByFoodId(food.getId());
        if (inventory == null || !inventory.isTrackInventory()) {
            return;
        }
        if (inventory.getAvailableQuantity() < quantity) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Insufficient stock for '" + food.getName() + "' (available: " + inventory.getAvailableQuantity() + ")"
            );
        }
        inventory.setReservedQuantity(inventory.getReservedQuantity() + quantity);
        inventoryItemRepository.persist(inventory);
    }

    /**
     * Commits previously reserved stock upon verified payment capture, guarded by idempotencyKey.
     */
    @Transactional
    public void commitReservedStockIdempotent(
        UserAccountEntity actor,
        Long foodId,
        int quantity,
        String idempotencyKey,
        String orderNumber
    ) {
        if (inventoryHistoryRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId).orElse(null);
        if (food == null) {
            return;
        }
        InventoryItemEntity inventory = lockInventoryByFoodId(foodId);
        if (inventory == null) {
            return;
        }

        int prevQty = inventory.getStockQuantity();
        int nextQty = prevQty;
        if (inventory.isTrackInventory()) {
            int nextReserved = Math.max(0, inventory.getReservedQuantity() - quantity);
            nextQty = Math.max(0, prevQty - quantity);
            inventory.setReservedQuantity(nextReserved);
            inventory.setStockQuantity(nextQty);
            inventoryItemRepository.persist(inventory);
            if (inventory.isOutOfStock()) {
                food.setAvailable(false);
                foodItemRepository.persist(food);
            }
        }

        UserAccountEntity managedActor = actor != null && actor.getId() != null
            ? userAccountRepository.findById(actor.getId())
            : null;
        InventoryHistoryEntity history = new InventoryHistoryEntity();
        history.setInventoryItem(inventory);
        history.setFoodItem(food);
        history.setActorUser(managedActor);
        history.setChangeType(InventoryChangeType.ORDER_DEDUCTION);
        history.setQuantityDelta(inventory.isTrackInventory() ? -(prevQty - nextQty) : 0);
        history.setPreviousQuantity(prevQty);
        history.setNewQuantity(nextQty);
        history.setIdempotencyKey(idempotencyKey);
        history.setReferenceId(orderNumber);
        history.setNotes("Order payment verified stock deduction");
        inventoryHistoryRepository.persist(history);
    }

    /**
     * Releases reserved stock when checkout payment fails, cancels, or is rejected, guarded by idempotencyKey.
     */
    @Transactional
    public void releaseReservedStockIdempotent(
        UserAccountEntity actor,
        Long foodId,
        int quantity,
        String idempotencyKey,
        String referenceId,
        String notes
    ) {
        if (inventoryHistoryRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId).orElse(null);
        if (food == null) {
            return;
        }
        InventoryItemEntity inventory = lockInventoryByFoodId(foodId);
        if (inventory == null) {
            return;
        }

        int prevQty = inventory.getStockQuantity();
        if (inventory.isTrackInventory()) {
            inventory.setReservedQuantity(Math.max(0, inventory.getReservedQuantity() - quantity));
            inventoryItemRepository.persist(inventory);
        }

        UserAccountEntity managedActor = actor != null && actor.getId() != null
            ? userAccountRepository.findById(actor.getId())
            : null;
        InventoryHistoryEntity history = new InventoryHistoryEntity();
        history.setInventoryItem(inventory);
        history.setFoodItem(food);
        history.setActorUser(managedActor);
        history.setChangeType(InventoryChangeType.ORDER_RELEASE);
        history.setQuantityDelta(0);
        history.setPreviousQuantity(prevQty);
        history.setNewQuantity(prevQty);
        history.setIdempotencyKey(idempotencyKey);
        history.setReferenceId(referenceId);
        history.setNotes(notes);
        inventoryHistoryRepository.persist(history);
    }

    /**
     * Restores committed stock back to stockQuantity when a confirmed order is cancelled before kitchen prep.
     */
    @Transactional
    public void restockCancelledOrderIdempotent(
        UserAccountEntity actor,
        Long foodId,
        int quantity,
        String idempotencyKey,
        String referenceId,
        String notes
    ) {
        if (inventoryHistoryRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId).orElse(null);
        if (food == null) {
            return;
        }
        InventoryItemEntity inventory = lockInventoryByFoodId(foodId);
        if (inventory == null) {
            return;
        }

        int prevQty = inventory.getStockQuantity();
        int newQty = prevQty + Math.max(0, quantity);
        if (inventory.isTrackInventory()) {
            inventory.setStockQuantity(newQty);
            inventoryItemRepository.persist(inventory);
        }

        UserAccountEntity managedActor = actor != null && actor.getId() != null
            ? userAccountRepository.findById(actor.getId())
            : null;
        InventoryHistoryEntity history = new InventoryHistoryEntity();
        history.setInventoryItem(inventory);
        history.setFoodItem(food);
        history.setActorUser(managedActor);
        history.setChangeType(InventoryChangeType.ORDER_RELEASE);
        history.setQuantityDelta(newQty - prevQty);
        history.setPreviousQuantity(prevQty);
        history.setNewQuantity(newQty);
        history.setIdempotencyKey(idempotencyKey);
        history.setReferenceId(referenceId);
        history.setNotes(notes);
        inventoryHistoryRepository.persist(history);
    }

    private InventoryItemEntity lockInventoryByFoodId(Long foodId) {
        List<InventoryItemEntity> rows = entityManager.createQuery(
            "SELECT inv FROM InventoryItemEntity inv WHERE inv.foodItem.id = :foodId",
            InventoryItemEntity.class
        )
            .setParameter("foodId", foodId)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .getResultList();
        return rows.isEmpty() ? null : rows.getFirst();
    }
}
