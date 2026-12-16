package com.ttncrm.shared.audit;

import com.ttncrm.shared.tenancy.TenantContext;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(String action, String entityType, UUID entityId, Map<String, Object> metadata) {
        var principal = TenantContext.get()
                .orElseThrow(() -> new IllegalStateException("TenantContext required for audit logging"));
        auditLogRepository.save(new AuditLogEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                principal.userId(),
                action,
                entityType,
                entityId,
                metadata
        ));
    }
}
