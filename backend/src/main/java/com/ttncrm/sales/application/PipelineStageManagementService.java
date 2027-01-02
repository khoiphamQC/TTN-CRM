package com.ttncrm.sales.application;

import com.ttncrm.authorization.application.RbacService;
import com.ttncrm.authorization.domain.PermissionKey;
import com.ttncrm.sales.domain.PipelineStageEntity;
import com.ttncrm.sales.persistence.OpportunityRepository;
import com.ttncrm.sales.persistence.PipelineStageRepository;
import com.ttncrm.sales.web.SalesDtos.CreatePipelineStageRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.sales.web.SalesDtos.ReorderPipelineStagesRequest;
import com.ttncrm.sales.web.SalesDtos.UpdatePipelineStageRequest;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PipelineStageManagementService {

    private static final int TEMP_POSITION_OFFSET = 1000;

    private final PipelineStageRepository stageRepository;
    private final OpportunityRepository opportunityRepository;
    private final AuditLogService auditLogService;
    private final RbacService rbacService;

    public PipelineStageManagementService(
            PipelineStageRepository stageRepository,
            OpportunityRepository opportunityRepository,
            AuditLogService auditLogService,
            RbacService rbacService
    ) {
        this.stageRepository = stageRepository;
        this.opportunityRepository = opportunityRepository;
        this.auditLogService = auditLogService;
        this.rbacService = rbacService;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public PipelineStageResponse createStage(CreatePipelineStageRequest request) {
        rbacService.requirePermission(PermissionKey.PIPELINE_MANAGE);
        UUID tenantId = TenantContext.requireTenantId();
        String trimmedName = request.name().trim();
        String code = toStageCode(trimmedName);

        if (stageRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new ApiException(HttpStatus.CONFLICT, "STAGE_ALREADY_EXISTS", "Stage với tên/mã này đã tồn tại");
        }

        List<PipelineStageEntity> existing = stageRepository.findAllByOrderByPositionAsc();
        int insertIndex = existing.size();
        for (int i = 0; i < existing.size(); i++) {
            if (existing.get(i).isClosedWon() || existing.get(i).isClosedLost()) {
                insertIndex = i;
                break;
            }
        }

        PipelineStageEntity created = new PipelineStageEntity(
                UUID.randomUUID(),
                tenantId,
                trimmedName,
                code,
                TEMP_POSITION_OFFSET * 2,
                request.probability(),
                false,
                false
        );

        List<PipelineStageEntity> ordered = new ArrayList<>(existing);
        ordered.add(insertIndex, created);
        stageRepository.saveAndFlush(created);
        applyTwoPhasePositions(ordered);

        auditLogService.record(
                "PIPELINE_STAGE_CREATED",
                "PIPELINE_STAGE",
                created.getId(),
                Map.of("name", created.getName(), "code", created.getCode(), "probability", created.getProbability())
        );

        return toResponse(created);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public PipelineStageResponse updateStage(UUID stageId, UpdatePipelineStageRequest request) {
        rbacService.requirePermission(PermissionKey.PIPELINE_MANAGE);
        UUID tenantId = TenantContext.requireTenantId();
        PipelineStageEntity stage = stageRepository.findByIdAndTenantId(stageId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Không tìm thấy Pipeline Stage"));

        stage.updateDetails(request.name().trim(), request.probability());
        PipelineStageEntity saved = stageRepository.save(stage);

        auditLogService.record(
                "PIPELINE_STAGE_UPDATED",
                "PIPELINE_STAGE",
                saved.getId(),
                Map.of("name", saved.getName(), "probability", saved.getProbability())
        );

        return toResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public List<PipelineStageResponse> reorderStages(ReorderPipelineStagesRequest request) {
        rbacService.requirePermission(PermissionKey.PIPELINE_MANAGE);
        List<PipelineStageEntity> existing = stageRepository.findAllByOrderByPositionAsc();
        List<UUID> requestedIds = request.stageIds();
        Set<UUID> uniqueRequested = new HashSet<>(requestedIds);

        if (uniqueRequested.size() != existing.size() || requestedIds.size() != existing.size()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_STAGE_ORDER",
                    "Danh sách sắp xếp phải chứa đầy đủ tất cả Pipeline Stage hiện có"
            );
        }

        Map<UUID, PipelineStageEntity> byId = existing.stream()
                .collect(Collectors.toMap(PipelineStageEntity::getId, Function.identity()));

        List<PipelineStageEntity> ordered = new ArrayList<>(existing.size());
        for (UUID id : requestedIds) {
            PipelineStageEntity stage = byId.get(id);
            if (stage == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STAGE_ORDER", "Stage không thuộc Organization này");
            }
            ordered.add(stage);
        }

        applyTwoPhasePositions(ordered);
        return ordered.stream().map(PipelineStageManagementService::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public void deleteStage(UUID stageId) {
        rbacService.requirePermission(PermissionKey.PIPELINE_MANAGE);
        UUID tenantId = TenantContext.requireTenantId();
        PipelineStageEntity stage = stageRepository.findByIdAndTenantId(stageId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Không tìm thấy Pipeline Stage"));

        if (stage.isClosedWon() || stage.isClosedLost()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "SYSTEM_STAGE_LOCKED",
                    "Không thể xóa stage hệ thống Closed Won / Closed Lost"
            );
        }

        if (opportunityRepository.existsByTenantIdAndStageId(tenantId, stageId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "STAGE_IN_USE",
                    "Không thể xóa stage đang có Opportunity sử dụng. Hãy chuyển các deal sang stage khác trước."
            );
        }

        stageRepository.delete(stage);
        stageRepository.flush();

        List<PipelineStageEntity> remaining = stageRepository.findAllByOrderByPositionAsc();
        applyTwoPhasePositions(remaining);

        auditLogService.record(
                "PIPELINE_STAGE_DELETED",
                "PIPELINE_STAGE",
                stageId,
                Map.of("name", stage.getName(), "code", stage.getCode())
        );
    }

    /**
     * Two-phase renumbering avoids violating UNIQUE (tenant_id, position) during swaps/inserts.
     */
    private void applyTwoPhasePositions(List<PipelineStageEntity> ordered) {
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).updatePosition(TEMP_POSITION_OFFSET + i + 1);
        }
        stageRepository.saveAllAndFlush(ordered);

        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).updatePosition(i + 1);
        }
        stageRepository.saveAllAndFlush(ordered);
    }

    private static String toStageCode(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isBlank()) {
            return "STAGE_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        }
        return normalized.length() > 64 ? normalized.substring(0, 64) : normalized;
    }

    private static PipelineStageResponse toResponse(PipelineStageEntity s) {
        return new PipelineStageResponse(
                s.getId(),
                s.getName(),
                s.getCode(),
                s.getPosition(),
                s.getProbability(),
                s.isClosedWon(),
                s.isClosedLost()
        );
    }
}
