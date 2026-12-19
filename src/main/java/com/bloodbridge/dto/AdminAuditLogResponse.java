package com.bloodbridge.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AdminAuditLogResponse(
        UUID id,
        UUID adminId,
        String action,
        String targetType,
        String targetId,
        Instant createdAt,
        Map<String, Object> metadata) {
}
