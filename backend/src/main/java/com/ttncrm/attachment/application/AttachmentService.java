package com.ttncrm.attachment.application;

import com.ttncrm.attachment.domain.AttachmentEntityType;
import com.ttncrm.attachment.domain.FileAttachmentEntity;
import com.ttncrm.attachment.persistence.FileAttachmentRepository;
import com.ttncrm.attachment.web.AttachmentDtos.AttachmentResponse;
import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.application.QuotationService;
import com.ttncrm.outsourcing.application.RequirementBriefService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import java.io.IOException;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "csv", "png", "jpg", "jpeg", "webp", "zip"
    );

    private final FileAttachmentRepository attachmentRepository;
    private final ObjectStoragePort objectStorage;
    private final StorageProperties storageProperties;
    private final RequirementBriefService briefService;
    private final QuotationService quotationService;
    private final ContractService contractService;
    private final AuditLogService auditLogService;

    public AttachmentService(
            FileAttachmentRepository attachmentRepository,
            ObjectStoragePort objectStorage,
            StorageProperties storageProperties,
            RequirementBriefService briefService,
            QuotationService quotationService,
            ContractService contractService,
            AuditLogService auditLogService
    ) {
        this.attachmentRepository = attachmentRepository;
        this.objectStorage = objectStorage;
        this.storageProperties = storageProperties;
        this.briefService = briefService;
        this.quotationService = quotationService;
        this.contractService = contractService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(AttachmentEntityType entityType, UUID entityId) {
        TenantPrincipal principal = requirePrincipal();
        verifyTargetExistsForTenant(entityType, entityId);
        return attachmentRepository
                .findAllByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
                        principal.tenantId(), entityType, entityId)
                .stream()
                .map(AttachmentService::toResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES', 'DELIVERY')")
    public AttachmentResponse upload(AttachmentEntityType entityType, UUID entityId, MultipartFile file) {
        TenantPrincipal principal = requirePrincipal();
        verifyTargetExistsForTenant(entityType, entityId);

        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Vui lòng chọn file hợp lệ (không rỗng)");
        }
        if (file.getSize() > storageProperties.getMaxFileSizeBytes()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", "Kích thước file vượt quá giới hạn 10MB");
        }

        String rawName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
        String baseName = Paths.get(rawName).getFileName().toString();
        String safeName = sanitizeFilename(baseName);
        String ext = extractExtension(safeName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "UNSUPPORTED_FILE_TYPE",
                    "Định dạng file không được hỗ trợ. Chỉ cho phép: pdf, doc(x), xls(x), ppt(x), txt, csv, png, jpg, webp, zip"
            );
        }

        String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                ? file.getContentType()
                : "application/octet-stream";

        UUID attachmentId = UUID.randomUUID();
        String storageKey = buildTenantStorageKey(principal.tenantId(), entityType, entityId, attachmentId, safeName);

        try {
            objectStorage.putObject(storageKey, file.getInputStream(), file.getSize(), contentType);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_READ_ERROR", "Không thể đọc dữ liệu file upload");
        }

        FileAttachmentEntity saved = attachmentRepository.save(new FileAttachmentEntity(
                attachmentId,
                principal.tenantId(),
                entityType,
                entityId,
                baseName.length() > 255 ? baseName.substring(0, 255) : baseName,
                contentType.length() > 150 ? contentType.substring(0, 150) : contentType,
                file.getSize(),
                storageKey,
                principal.userId(),
                Instant.now()
        ));

        auditLogService.record(
                "ATTACHMENT_UPLOADED",
                "FILE_ATTACHMENT",
                saved.getId(),
                Map.of(
                        "entityType", entityType.name(),
                        "entityId", entityId.toString(),
                        "fileSize", saved.getFileSize()
                )
        );

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public DownloadedFile download(UUID attachmentId) {
        TenantPrincipal principal = requirePrincipal();
        FileAttachmentEntity entity = attachmentRepository.findByIdAndTenantId(attachmentId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ATTACHMENT_NOT_FOUND", "Không tìm thấy file đính kèm"));

        String expectedPrefix = principal.tenantId() + "/";
        if (!entity.getStorageKey().startsWith(expectedPrefix)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "TENANT_ISOLATION_VIOLATION", "Truy cập file không hợp lệ");
        }

        verifyTargetExistsForTenant(entity.getEntityType(), entity.getEntityId());

        byte[] content = objectStorage.getObject(entity.getStorageKey());
        return new DownloadedFile(entity.getOriginalFilename(), entity.getContentType(), content);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES', 'DELIVERY')")
    public void delete(UUID attachmentId) {
        TenantPrincipal principal = requirePrincipal();
        FileAttachmentEntity entity = attachmentRepository.findByIdAndTenantId(attachmentId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ATTACHMENT_NOT_FOUND", "Không tìm thấy file đính kèm"));

        boolean isPrivileged = "ORG_ADMIN".equals(principal.role()) || "SALES_MANAGER".equals(principal.role());
        if (!isPrivileged && !entity.getUploadedBy().equals(principal.userId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Chỉ người tải lên hoặc Quản lý mới được xóa file này");
        }

        objectStorage.deleteObject(entity.getStorageKey());
        attachmentRepository.delete(entity);

        auditLogService.record(
                "ATTACHMENT_DELETED",
                "FILE_ATTACHMENT",
                entity.getId(),
                Map.of("entityType", entity.getEntityType().name(), "entityId", entity.getEntityId().toString())
        );
    }

    private void verifyTargetExistsForTenant(AttachmentEntityType entityType, UUID entityId) {
        switch (entityType) {
            case REQUIREMENT_BRIEF -> briefService.verifyExistsForTenant(entityId);
            case QUOTATION -> quotationService.verifyExistsForTenant(entityId);
            case CONTRACT -> contractService.verifyExistsForTenant(entityId);
        }
    }

    private static String buildTenantStorageKey(
            UUID tenantId,
            AttachmentEntityType entityType,
            UUID entityId,
            UUID attachmentId,
            String safeFilename
    ) {
        return tenantId + "/"
                + entityType.name().toLowerCase(Locale.ROOT) + "/"
                + entityId + "/"
                + attachmentId + "_" + safeFilename;
    }

    private static String sanitizeFilename(String name) {
        String cleaned = name.replaceAll("[^A-Za-z0-9._-]", "_");
        if (cleaned.isBlank() || cleaned.equals(".") || cleaned.equals("..")) {
            return "file.bin";
        }
        return cleaned.length() > 120 ? cleaned.substring(cleaned.length() - 120) : cleaned;
    }

    private static String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private static AttachmentResponse toResponse(FileAttachmentEntity entity) {
        return new AttachmentResponse(
                entity.getId(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getOriginalFilename(),
                entity.getContentType(),
                entity.getFileSize(),
                entity.getUploadedBy(),
                entity.getCreatedAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }

    public record DownloadedFile(String filename, String contentType, byte[] content) {
    }
}
