package com.ttncrm.workflow.web;

import com.ttncrm.workflow.domain.CustomFieldEntityType;
import com.ttncrm.workflow.domain.CustomFieldType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CustomFieldDtos {

    private CustomFieldDtos() {}

    public record CreateCustomFieldRequest(
            @NotNull CustomFieldEntityType entityType,
            @NotBlank @Size(max = 64) String fieldKey,
            @NotBlank @Size(max = 128) String label,
            @NotNull CustomFieldType fieldType,
            List<String> options,
            boolean required,
            int displayOrder
    ) {}

    public record CustomFieldDefinitionResponse(
            UUID id,
            CustomFieldEntityType entityType,
            String fieldKey,
            String label,
            CustomFieldType fieldType,
            List<String> options,
            boolean required,
            int displayOrder,
            Instant createdAt
    ) {}

    public record UpsertCustomFieldValuesRequest(
            @NotNull Map<String, Object> values
    ) {}

    public record CustomFieldValuesResponse(
            CustomFieldEntityType entityType,
            UUID entityId,
            Map<String, Object> values
    ) {}
}
