package com.ttncrm.workflow.application;

import com.ttncrm.crm.application.LeadService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.workflow.domain.CustomFieldDefinitionEntity;
import com.ttncrm.workflow.domain.CustomFieldEntityType;
import com.ttncrm.workflow.domain.CustomFieldType;
import com.ttncrm.workflow.domain.CustomFieldValueEntity;
import com.ttncrm.workflow.persistence.CustomFieldDefinitionRepository;
import com.ttncrm.workflow.persistence.CustomFieldValueRepository;
import com.ttncrm.workflow.web.CustomFieldDtos.CreateCustomFieldRequest;
import com.ttncrm.workflow.web.CustomFieldDtos.CustomFieldDefinitionResponse;
import com.ttncrm.workflow.web.CustomFieldDtos.CustomFieldValuesResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomFieldService {

    private static final Pattern FIELD_KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,63}$");

    private final CustomFieldDefinitionRepository definitionRepository;
    private final CustomFieldValueRepository valueRepository;
    private final LeadService leadService;
    private final OpportunityService opportunityService;
    private final AuditLogService auditLogService;

    public CustomFieldService(
            CustomFieldDefinitionRepository definitionRepository,
            CustomFieldValueRepository valueRepository,
            LeadService leadService,
            OpportunityService opportunityService,
            AuditLogService auditLogService
    ) {
        this.definitionRepository = definitionRepository;
        this.valueRepository = valueRepository;
        this.leadService = leadService;
        this.opportunityService = opportunityService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<CustomFieldDefinitionResponse> listDefinitions(CustomFieldEntityType entityType) {
        requirePrincipal();
        List<CustomFieldDefinitionEntity> defs = entityType != null
                ? definitionRepository.findAllByEntityTypeOrderByDisplayOrderAscCreatedAtAsc(entityType)
                : definitionRepository.findAllByOrderByEntityTypeAscDisplayOrderAscCreatedAtAsc();
        return defs.stream().map(CustomFieldService::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public CustomFieldDefinitionResponse createDefinition(CreateCustomFieldRequest request) {
        TenantPrincipal principal = requirePrincipal();
        String key = request.fieldKey().trim().toLowerCase(Locale.ROOT);
        if (!FIELD_KEY_PATTERN.matcher(key).matches()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_FIELD_KEY",
                    "fieldKey must start with a lowercase letter and contain only lowercase letters, numbers, or underscores"
            );
        }

        if (definitionRepository.findByTenantIdAndEntityTypeAndFieldKey(
                principal.tenantId(), request.entityType(), key).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "CUSTOM_FIELD_EXISTS",
                    "Custom field key already exists for " + request.entityType()
            );
        }

        List<String> options = request.options() != null
                ? request.options().stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList()
                : List.of();
        if (request.fieldType() == CustomFieldType.SELECT && options.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "SELECT_OPTIONS_REQUIRED",
                    "SELECT custom field requires at least one option"
            );
        }

        CustomFieldDefinitionEntity saved = definitionRepository.save(new CustomFieldDefinitionEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                request.entityType(),
                key,
                request.label().trim(),
                request.fieldType(),
                request.fieldType() == CustomFieldType.SELECT ? options : List.of(),
                request.required(),
                request.displayOrder()
        ));

        auditLogService.record(
                "CUSTOM_FIELD_CREATED",
                "CUSTOM_FIELD",
                saved.getId(),
                Map.of("entityType", saved.getEntityType().name(), "fieldKey", saved.getFieldKey())
        );

        return toResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public void deleteDefinition(UUID definitionId) {
        TenantPrincipal principal = requirePrincipal();
        CustomFieldDefinitionEntity entity = definitionRepository.findByIdAndTenantId(definitionId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CUSTOM_FIELD_NOT_FOUND", "Custom field not found"));
        definitionRepository.delete(entity);
    }

    @Transactional(readOnly = true)
    public CustomFieldValuesResponse getValues(CustomFieldEntityType entityType, UUID entityId) {
        TenantPrincipal principal = requirePrincipal();
        verifyEntityAccess(entityType, entityId);
        Map<String, Object> values = valueRepository
                .findByTenantIdAndEntityTypeAndEntityId(principal.tenantId(), entityType, entityId)
                .map(CustomFieldValueEntity::getFieldValues)
                .orElse(Map.of());
        return new CustomFieldValuesResponse(entityType, entityId, values);
    }

    @Transactional
    public CustomFieldValuesResponse upsertValues(
            CustomFieldEntityType entityType,
            UUID entityId,
            Map<String, Object> rawValues
    ) {
        TenantPrincipal principal = requirePrincipal();
        verifyEntityAccess(entityType, entityId);

        List<CustomFieldDefinitionEntity> defs =
                definitionRepository.findAllByEntityTypeOrderByDisplayOrderAscCreatedAtAsc(entityType);
        Map<String, CustomFieldDefinitionEntity> defByKey = defs.stream()
                .collect(Collectors.toMap(CustomFieldDefinitionEntity::getFieldKey, d -> d, (a, b) -> a));

        Map<String, Object> sanitized = new LinkedHashMap<>();
        if (rawValues != null) {
            for (var entry : rawValues.entrySet()) {
                CustomFieldDefinitionEntity def = defByKey.get(entry.getKey());
                if (def == null) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "UNKNOWN_CUSTOM_FIELD",
                            "Unknown custom field key: " + entry.getKey()
                    );
                }
                Object value = entry.getValue();
                if (value == null || (value instanceof String s && s.isBlank())) {
                    continue;
                }
                sanitized.put(def.getFieldKey(), validateAndNormalizeValue(def, value));
            }
        }

        for (CustomFieldDefinitionEntity def : defs) {
            if (def.isRequired() && !sanitized.containsKey(def.getFieldKey())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "REQUIRED_CUSTOM_FIELD_MISSING",
                        "Required custom field is missing: " + def.getLabel()
                );
            }
        }

        CustomFieldValueEntity entity = valueRepository
                .findByTenantIdAndEntityTypeAndEntityId(principal.tenantId(), entityType, entityId)
                .orElseGet(() -> new CustomFieldValueEntity(
                        UUID.randomUUID(),
                        principal.tenantId(),
                        entityType,
                        entityId,
                        sanitized,
                        principal.userId()
                ));
        entity.updateValues(sanitized, principal.userId());
        CustomFieldValueEntity saved = valueRepository.save(entity);

        return new CustomFieldValuesResponse(entityType, entityId, saved.getFieldValues());
    }

    private void verifyEntityAccess(CustomFieldEntityType entityType, UUID entityId) {
        if (entityType == CustomFieldEntityType.LEAD) {
            leadService.getLead(entityId);
        } else {
            opportunityService.getOpportunity(entityId);
        }
    }

    private static Object validateAndNormalizeValue(CustomFieldDefinitionEntity def, Object rawValue) {
        return switch (def.getFieldType()) {
            case TEXT -> String.valueOf(rawValue).trim();
            case NUMBER -> {
                try {
                    if (rawValue instanceof Number n) {
                        yield new BigDecimal(n.toString());
                    }
                    yield new BigDecimal(String.valueOf(rawValue).trim());
                } catch (NumberFormatException ex) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "INVALID_CUSTOM_FIELD_VALUE",
                            "Field '" + def.getLabel() + "' must be a valid number"
                    );
                }
            }
            case DATE -> {
                String text = String.valueOf(rawValue).trim();
                try {
                    yield LocalDate.parse(text).toString();
                } catch (DateTimeParseException ex) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "INVALID_CUSTOM_FIELD_VALUE",
                            "Field '" + def.getLabel() + "' must be an ISO date (YYYY-MM-DD)"
                    );
                }
            }
            case SELECT -> {
                String text = String.valueOf(rawValue).trim();
                if (!def.getOptions().contains(text)) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "INVALID_CUSTOM_FIELD_VALUE",
                            "Invalid option '" + text + "' for field '" + def.getLabel() + "'"
                    );
                }
                yield text;
            }
        };
    }

    private static CustomFieldDefinitionResponse toResponse(CustomFieldDefinitionEntity d) {
        return new CustomFieldDefinitionResponse(
                d.getId(),
                d.getEntityType(),
                d.getFieldKey(),
                d.getLabel(),
                d.getFieldType(),
                d.getOptions(),
                d.isRequired(),
                d.getDisplayOrder(),
                d.getCreatedAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
