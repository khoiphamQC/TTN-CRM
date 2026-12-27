package com.ttncrm.workflow.web;

import com.ttncrm.workflow.application.CustomFieldService;
import com.ttncrm.workflow.domain.CustomFieldEntityType;
import com.ttncrm.workflow.web.CustomFieldDtos.CreateCustomFieldRequest;
import com.ttncrm.workflow.web.CustomFieldDtos.CustomFieldDefinitionResponse;
import com.ttncrm.workflow.web.CustomFieldDtos.CustomFieldValuesResponse;
import com.ttncrm.workflow.web.CustomFieldDtos.UpsertCustomFieldValuesRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/custom-fields")
public class CustomFieldController {

    private final CustomFieldService customFieldService;

    public CustomFieldController(CustomFieldService customFieldService) {
        this.customFieldService = customFieldService;
    }

    @GetMapping
    public List<CustomFieldDefinitionResponse> listDefinitions(
            @RequestParam(required = false) CustomFieldEntityType entityType
    ) {
        return customFieldService.listDefinitions(entityType);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomFieldDefinitionResponse createDefinition(@Valid @RequestBody CreateCustomFieldRequest request) {
        return customFieldService.createDefinition(request);
    }

    @DeleteMapping("/{definitionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDefinition(@PathVariable UUID definitionId) {
        customFieldService.deleteDefinition(definitionId);
    }

    @GetMapping("/values/{entityType}/{entityId}")
    public CustomFieldValuesResponse getValues(
            @PathVariable CustomFieldEntityType entityType,
            @PathVariable UUID entityId
    ) {
        return customFieldService.getValues(entityType, entityId);
    }

    @PutMapping("/values/{entityType}/{entityId}")
    public CustomFieldValuesResponse upsertValues(
            @PathVariable CustomFieldEntityType entityType,
            @PathVariable UUID entityId,
            @Valid @RequestBody UpsertCustomFieldValuesRequest request
    ) {
        return customFieldService.upsertValues(entityType, entityId, request.values());
    }
}
