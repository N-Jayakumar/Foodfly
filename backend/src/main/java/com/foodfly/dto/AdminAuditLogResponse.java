package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminAuditLogResponse(
    Long id,
    Long actorUserId,
    String actorRole,
    String action,
    String entityType,
    String entityId,
    String ipAddress,
    String detailsJson,
    Instant createdAt
) {}
