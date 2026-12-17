package com.ttncrm.notification.application;

import java.util.UUID;

public record EmailJobMessage(UUID outboxId, UUID tenantId) {
}
