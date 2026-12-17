package com.foodfly.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodfly.dto.Phase9Dtos.RealtimeEventMessage;
import io.quarkus.websockets.next.WebSocketConnection;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory WebSocket channel registry for authenticated FoodFly real-time events.
 */
@ApplicationScoped
public class RealtimeHubService {

    public record ConnectionPrincipal(Long userId, Set<String> roles) {}

    @Inject
    ObjectMapper objectMapper;

    private final Map<String, WebSocketConnection> connections = new ConcurrentHashMap<>();
    private final Map<String, ConnectionPrincipal> principals = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> channelSubscribers = new ConcurrentHashMap<>();

    public void register(WebSocketConnection conn, Long userId, Set<String> roles) {
        connections.put(conn.id(), conn);
        principals.put(conn.id(), new ConnectionPrincipal(userId, roles));
    }

    public ConnectionPrincipal getPrincipal(String connectionId) {
        return principals.get(connectionId);
    }

    public void subscribe(String connectionId, String channel) {
        channelSubscribers.computeIfAbsent(channel, k -> ConcurrentHashMap.newKeySet()).add(connectionId);
    }

    public void unsubscribe(String connectionId, String channel) {
        Set<String> subs = channelSubscribers.get(channel);
        if (subs != null) {
            subs.remove(connectionId);
        }
    }

    public void unregister(String connectionId) {
        connections.remove(connectionId);
        principals.remove(connectionId);
        for (Set<String> subs : channelSubscribers.values()) {
            subs.remove(connectionId);
        }
    }

    public void publish(String channel, String eventType, String title, String message, Object payload) {
        Set<String> subs = channelSubscribers.get(channel);
        if (subs == null || subs.isEmpty()) {
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(
                new RealtimeEventMessage(channel, eventType, title, message, payload, Instant.now())
            );
        } catch (JsonProcessingException e) {
            return;
        }
        for (String connId : subs) {
            WebSocketConnection conn = connections.get(connId);
            if (conn != null && conn.isOpen()) {
                conn.sendText(json).subscribe().with(ignored -> {}, err -> {});
            } else {
                subs.remove(connId);
            }
        }
    }

    public int activeConnectionCount() {
        return connections.size();
    }
}
