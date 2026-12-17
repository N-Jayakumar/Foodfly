package com.foodfly.service;

import com.foodfly.dto.AddressRequest;
import com.foodfly.dto.AddressResponse;
import com.foodfly.entity.AddressEntity;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.AddressMapper;
import com.foodfly.repository.AddressRepository;
import com.foodfly.repository.ServiceZoneRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.util.List;

/**
 * Customer address CRUD service enforcing strict per-user ownership and single default address invariants.
 */
@ApplicationScoped
public class CustomerAddressService {

    @Inject
    AddressRepository addressRepository;

    @Inject
    ServiceZoneRepository serviceZoneRepository;

    @Inject
    com.foodfly.repository.UserAccountRepository userAccountRepository;

    public List<AddressResponse> listMyAddresses(UserAccountEntity customer) {
        return addressRepository.findByUserIdOrdered(customer.getId()).stream()
            .map(AddressMapper::toResponse)
            .toList();
    }

    public AddressResponse getMyAddress(UserAccountEntity customer, Long addressId) {
        AddressEntity entity = findOwnedAddress(customer, addressId);
        return AddressMapper.toResponse(entity);
    }

    @Transactional
    public AddressResponse createAddress(UserAccountEntity customer, AddressRequest request) {
        UserAccountEntity managedCustomer = userAccountRepository.findByIdOptional(customer.getId())
            .orElseThrow(() -> new ApiException(Response.Status.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "User not found"));
        long existingCount = addressRepository.countByUserId(managedCustomer.getId());
        boolean makeDefault = request.defaultAddress() || existingCount == 0;

        if (makeDefault && existingCount > 0) {
            addressRepository.clearDefaultForUser(managedCustomer.getId());
        }

        AddressEntity entity = new AddressEntity();
        entity.setUser(managedCustomer);
        applyFields(entity, request, makeDefault);
        addressRepository.persist(entity);
        return AddressMapper.toResponse(entity);
    }

    @Transactional
    public AddressResponse updateAddress(UserAccountEntity customer, Long addressId, AddressRequest request) {
        AddressEntity entity = findOwnedAddress(customer, addressId);

        boolean makeDefault = request.defaultAddress();
        if (makeDefault) {
            addressRepository.clearDefaultForUser(customer.getId());
        } else if (entity.isDefaultAddress()) {
            long total = addressRepository.countByUserId(customer.getId());
            if (total == 1) {
                makeDefault = true;
            }
        }

        applyFields(entity, request, makeDefault);
        addressRepository.persist(entity);
        return AddressMapper.toResponse(entity);
    }

    @Transactional
    public AddressResponse setDefaultAddress(UserAccountEntity customer, Long addressId) {
        AddressEntity entity = findOwnedAddress(customer, addressId);
        addressRepository.clearDefaultForUser(customer.getId());
        entity.setDefaultAddress(true);
        addressRepository.persist(entity);
        return AddressMapper.toResponse(entity);
    }

    @Transactional
    public void deleteAddress(UserAccountEntity customer, Long addressId) {
        AddressEntity entity = findOwnedAddress(customer, addressId);
        boolean wasDefault = entity.isDefaultAddress();
        addressRepository.delete(entity);

        if (wasDefault) {
            List<AddressEntity> remaining = addressRepository.findByUserIdOrdered(customer.getId());
            if (!remaining.isEmpty()) {
                AddressEntity nextDefault = remaining.getFirst();
                nextDefault.setDefaultAddress(true);
                addressRepository.persist(nextDefault);
            }
        }
    }

    private AddressEntity findOwnedAddress(UserAccountEntity customer, Long addressId) {
        AddressEntity entity = addressRepository.findByIdOptional(addressId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Address not found"
            ));

        if (!entity.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to access this address"
            );
        }
        return entity;
    }

    private void applyFields(AddressEntity entity, AddressRequest request, boolean isDefault) {
        entity.setRecipientName(request.recipientName().trim());
        entity.setPhoneNumber(AuthService.normalizeIndianPhone(request.phoneNumber()));
        entity.setBuildingDetails(request.buildingDetails().trim());
        entity.setStreet(request.street().trim());
        entity.setArea(request.area().trim());
        entity.setCity(request.city().trim());
        entity.setState(request.state().trim());
        entity.setPostalCode(request.postalCode().trim());
        entity.setLandmark(request.landmark() == null || request.landmark().isBlank() ? null : request.landmark().trim());
        entity.setAddressType(request.addressType());
        entity.setDefaultAddress(isDefault);

        if (request.city().trim().equalsIgnoreCase("Chennai")) {
            ServiceZoneEntity chennaiZone = serviceZoneRepository.findByCode("CHENNAI_CORE").orElse(null);
            entity.setServiceZone(chennaiZone);
        } else {
            entity.setServiceZone(null);
        }
    }
}
