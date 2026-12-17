package com.foodfly.mapper;

import com.foodfly.dto.AddressResponse;
import com.foodfly.entity.AddressEntity;

/**
 * Maps customer address entities to API DTOs.
 */
public final class AddressMapper {

    private AddressMapper() {
    }

    public static AddressResponse toResponse(AddressEntity entity) {
        return new AddressResponse(
            entity.getId(),
            entity.getRecipientName(),
            entity.getPhoneNumber(),
            entity.getBuildingDetails(),
            entity.getStreet(),
            entity.getArea(),
            entity.getCity(),
            entity.getState(),
            entity.getPostalCode(),
            entity.getLandmark(),
            entity.getAddressType(),
            entity.isDefaultAddress(),
            entity.getServiceZone() != null ? entity.getServiceZone().getCode() : null,
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }
}
