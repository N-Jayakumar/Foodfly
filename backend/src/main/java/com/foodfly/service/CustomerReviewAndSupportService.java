package com.foodfly.service;

import com.foodfly.dto.AdminPortalDtos.AdminRefundView;
import com.foodfly.dto.AdminPortalDtos.AdminSupportTicketView;
import com.foodfly.dto.AdminPortalDtos.CreateRefundRequest;
import com.foodfly.dto.AdminPortalDtos.CreateSupportTicketRequest;
import com.foodfly.dto.Phase10Dtos.CustomerSupportCreateRequest;
import com.foodfly.dto.Phase10Dtos.OrderReviewView;
import com.foodfly.dto.Phase10Dtos.SubmitReviewRequest;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.OrderReviewEntity;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.OrderReviewRepository;
import com.foodfly.repository.RefundRequestRepository;
import com.foodfly.repository.SupportTicketRepository;
import com.foodfly.repository.UserProfileRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@ApplicationScoped
public class CustomerReviewAndSupportService {

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderReviewRepository reviewRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    SupportTicketRepository supportTicketRepository;

    @Inject
    RefundRequestRepository refundRequestRepository;

    @Inject
    AdminPortalService adminPortalService;

    @Transactional
    public OrderReviewView submitReview(UserAccountEntity customer, Long orderId, SubmitReviewRequest req) {
        OrderEntity order = orderRepository.findByIdOptional(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You can only review your own orders"
            );
        }
        if (order.getOrderStatus() != OrderStatus.DELIVERED) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Reviews can only be submitted after an order is DELIVERED"
            );
        }
        if (reviewRepository.findByOrderId(orderId).isPresent()) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "A review has already been submitted for this order"
            );
        }

        OrderReviewEntity entity = new OrderReviewEntity();
        entity.setOrder(order);
        entity.setCustomer(customer);
        entity.setRestaurant(order.getRestaurant());
        entity.setRating(req.rating());
        entity.setComment(req.comment() == null || req.comment().isBlank() ? null : req.comment().trim());
        reviewRepository.persist(entity);
        reviewRepository.getEntityManager().flush();

        // Recompute restaurant average rating from persisted reviews
        List<OrderReviewEntity> restReviews = reviewRepository.findByRestaurantId(order.getRestaurant().getId());
        double avg = restReviews.stream().mapToInt(OrderReviewEntity::getRating).average().orElse(0.0);
        RestaurantEntity rest = order.getRestaurant();
        rest.setRatingAvg(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));

        return toReviewView(entity);
    }

    public OrderReviewView getOrderReview(UserAccountEntity customer, Long orderId) {
        OrderEntity order = orderRepository.findByIdOptional(orderId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "Access denied"
            );
        }
        return reviewRepository.findByOrderId(orderId).map(this::toReviewView).orElse(null);
    }

    public List<OrderReviewView> listRestaurantReviews(Long restaurantId) {
        return reviewRepository.findByRestaurantId(restaurantId).stream()
            .map(this::toReviewView)
            .toList();
    }

    public List<AdminSupportTicketView> listMyTickets(UserAccountEntity customer) {
        return supportTicketRepository.find("user.id = ?1 ORDER BY createdAt DESC", customer.getId())
            .list().stream()
            .map(t -> new AdminSupportTicketView(
                t.getId(),
                t.getTicketNumber(),
                t.getUser().getId(),
                t.getUser().getEmail(),
                t.getOrder() == null ? null : t.getOrder().getId(),
                t.getOrder() == null ? null : t.getOrder().getOrderNumber(),
                t.getSubject(),
                t.getDescription(),
                t.getCategory(),
                t.getPriority(),
                t.getStatus(),
                t.getAssignedAdmin() == null ? null : t.getAssignedAdmin().getId(),
                t.getAssignedAdmin() == null ? null : t.getAssignedAdmin().getEmail(),
                t.getAdminNotes(),
                t.getResolutionNotes(),
                t.getResolvedAt(),
                t.getCreatedAt()
            ))
            .toList();
    }

    @Transactional
    public AdminSupportTicketView createMyTicket(
        UserAccountEntity customer,
        CustomerSupportCreateRequest req,
        String ip
    ) {
        if (req.orderId() != null) {
            OrderEntity order = orderRepository.findByIdOptional(req.orderId())
                .orElseThrow(() -> new ApiException(
                    Response.Status.NOT_FOUND,
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Order not found"
                ));
            if (!order.getUser().getId().equals(customer.getId())) {
                throw new ApiException(
                    Response.Status.FORBIDDEN,
                    ErrorCode.FORBIDDEN,
                    "You can only open a support ticket for your own order"
                );
            }
        }
        return adminPortalService.createSupportTicket(
            customer,
            new CreateSupportTicketRequest(
                customer.getId(),
                req.orderId(),
                req.subject(),
                req.description(),
                req.category(),
                req.priority()
            ),
            ip
        );
    }

    public List<AdminRefundView> listMyRefunds(UserAccountEntity customer) {
        return refundRequestRepository.find("requestedByUser.id = ?1 ORDER BY createdAt DESC", customer.getId())
            .list().stream()
            .map(r -> new AdminRefundView(
                r.getId(),
                r.getOrder().getId(),
                r.getOrder().getOrderNumber(),
                r.getPayment().getId(),
                r.getPayment().getPaymentReference(),
                r.getRequestedByUser().getEmail(),
                r.getReviewedByAdmin() == null ? null : r.getReviewedByAdmin().getEmail(),
                r.getAmountPaise(),
                BigDecimal.valueOf(r.getAmountPaise()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP),
                r.getStatus(),
                r.getReason(),
                r.getAdminNotes(),
                r.getGatewayRefundId(),
                r.getReviewedAt(),
                r.getCompletedAt(),
                r.getCreatedAt()
            ))
            .toList();
    }

    @Transactional
    public AdminRefundView requestMyRefund(UserAccountEntity customer, CreateRefundRequest req, String ip) {
        OrderEntity order = orderRepository.findByIdOptional(req.orderId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Order not found"
            ));
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You can only request refunds for your own orders"
            );
        }
        return adminPortalService.createRefundRequest(customer, req, ip);
    }

    private OrderReviewView toReviewView(OrderReviewEntity r) {
        UserProfileEntity profile = userProfileRepository.findByUserId(r.getCustomer().getId()).orElse(null);
        return new OrderReviewView(
            r.getId(),
            r.getOrder().getId(),
            r.getOrder().getOrderNumber(),
            r.getRestaurant().getId(),
            r.getRestaurant().getName(),
            profile == null ? "Customer" : profile.getFullName(),
            r.getRating(),
            r.getComment(),
            r.getCreatedAt()
        );
    }
}
