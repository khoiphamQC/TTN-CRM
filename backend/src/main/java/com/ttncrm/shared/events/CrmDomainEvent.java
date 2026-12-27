package com.ttncrm.shared.events;

import java.util.Map;
import java.util.UUID;

public record CrmDomainEvent(
        UUID tenantId,
        UUID actorId,
        String eventType,
        String entityType,
        UUID entityId,
        String title,
        UUID ownerId,
        Map<String, Object> payload
) {}
