package com.foodfly.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.OrderRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.RealtimeHubService;
import com.foodfly.service.RealtimeHubService.ConnectionPrincipal;
import io.quarkus.websockets.next.CloseReason;
import io.quarkus.websockets.next.OnClose;
import io.quarkus.websockets.next.OnOpen;
import io.quarkus.websockets.next.OnTextMessage;
import io.quarkus.websockets.next.WebSocket;
import io.quarkus.websockets.next.WebSocketConnection;
import io.smallrye.jwt.auth.principal.JWTParser;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Authenticated WebSocket gateway (/ws/realtime?token=JWT) with strict channel authorization.
 */
@WebSocket(path = "/ws/realtime")
public class FoodFlyWebSocketEndpoint {

    @Inject
    JWTParser jwtParser;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    OrderRepository orderRepository;

    @Inject
    RealtimeHubService realtimeHub;

    @Inject
    ObjectMapper objectMapper;

    @OnOpen
    @Transactional
    public void onOpen(WebSocketConnection conn) {
        String token = extractToken(conn.handshakeRequest().query());
        if (token == null || token.isBlank()) {
            conn.closeAndAwait(new CloseReason(4401, "Missing JWT token"));
            return;
        }
        try {
            JsonWebToken jwt = jwtParser.parse(token);
            String subject = jwt.getSubject();
            UserAccountEntity user = userAccountRepository.find("uuid", subject).firstResultOptional().orElse(null);
            if (user == null || user.getStatus() != UserStatus.ACTIVE) {
                conn.closeAndAwait(new CloseReason(4403, "Account inactive or not found"));
                return;
            }
            Object tvClaim = jwt.getClaim("tokenVersion");
            if (tvClaim != null && Long.parseLong(String.valueOf(tvClaim)) != user.getTokenVersion()) {
                conn.closeAndAwait(new CloseReason(4401, "Session token has been revoked"));
                return;
            }
            Set<String> roles = jwt.getGroups();
            realtimeHub.register(conn, user.getId(), roles);
            // Auto-subscribe user to their personal notification channel
            realtimeHub.subscribe(conn.id(), "user:" + user.getId());
            conn.sendTextAndAwait("{\"eventType\":\"CONNECTED\",\"userId\":" + user.getId() + "}");
        } catch (Exception e) {
            conn.closeAndAwait(new CloseReason(4401, "Invalid JWT token"));
        }
    }

    @OnTextMessage
    @Transactional
    public String onMessage(String rawMessage, WebSocketConnection conn) {
        ConnectionPrincipal principal = realtimeHub.getPrincipal(conn.id());
        if (principal == null) {
            return "{\"eventType\":\"ERROR\",\"message\":\"Unauthorized connection\"}";
        }
        try {
            JsonNode node = objectMapper.readTree(rawMessage);
            String action = node.path("action").asText("");
            if ("PING".equalsIgnoreCase(action)) {
                return "{\"eventType\":\"PONG\"}";
            }
            String channel = node.path("channel").asText("");
            if ("SUBSCRIBE".equalsIgnoreCase(action)) {
                if (!isAuthorizedForChannel(principal, channel)) {
                    return "{\"eventType\":\"ERROR\",\"message\":\"Forbidden channel subscription: " + channel + "\"}";
                }
                realtimeHub.subscribe(conn.id(), channel);
                return "{\"eventType\":\"SUBSCRIBED\",\"channel\":\"" + channel + "\"}";
            }
            if ("UNSUBSCRIBE".equalsIgnoreCase(action)) {
                realtimeHub.unsubscribe(conn.id(), channel);
                return "{\"eventType\":\"UNSUBSCRIBED\",\"channel\":\"" + channel + "\"}";
            }
            return "{\"eventType\":\"ERROR\",\"message\":\"Unsupported WebSocket action\"}";
        } catch (Exception e) {
            return "{\"eventType\":\"ERROR\",\"message\":\"Invalid JSON payload\"}";
        }
    }

    @OnClose
    public void onClose(WebSocketConnection conn) {
        realtimeHub.unregister(conn.id());
    }

    private boolean isAuthorizedForChannel(ConnectionPrincipal principal, String channel) {
        if (channel == null || channel.isBlank()) {
            return false;
        }
        if (principal.roles().contains(RoleConstants.ADMIN)) {
            if ("admin:platform".equals(channel) || channel.startsWith("order:") || channel.startsWith("restaurant:")) {
                return true;
            }
            if (channel.startsWith("user:") || channel.startsWith("customer:") || channel.startsWith("partner:")) {
                String suffix = channel.substring(channel.indexOf(':') + 1);
                return String.valueOf(principal.userId()).equals(suffix);
            }
            return false;
        }
        if ("admin:platform".equals(channel)) {
            return false;
        }
        if (channel.startsWith("user:") || channel.startsWith("customer:") || channel.startsWith("partner:")) {
            String suffix = channel.substring(channel.indexOf(':') + 1);
            return String.valueOf(principal.userId()).equals(suffix);
        }
        if (channel.startsWith("restaurant:")) {
            if (!principal.roles().contains(RoleConstants.RESTAURANT_OWNER)) {
                return false;
            }
            try {
                long restId = Long.parseLong(channel.substring("restaurant:".length()));
                RestaurantEntity rest = restaurantRepository.findByIdOptional(restId).orElse(null);
                return rest != null && rest.getOwner().getId().equals(principal.userId());
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if (channel.startsWith("order:")) {
            try {
                long orderId = Long.parseLong(channel.substring("order:".length()));
                OrderEntity order = orderRepository.findByIdOptional(orderId).orElse(null);
                if (order == null) {
                    return false;
                }
                if (order.getUser().getId().equals(principal.userId())) {
                    return true;
                }
                if (principal.roles().contains(RoleConstants.RESTAURANT_OWNER)
                    && order.getRestaurant().getOwner().getId().equals(principal.userId())) {
                    return true;
                }
                return false;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }

    private static String extractToken(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0 && "token".equals(pair.substring(0, idx))) {
                return URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
