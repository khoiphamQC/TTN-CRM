package com.ttncrm.attachment.persistence;

import com.ttncrm.attachment.domain.AttachmentEntityType;
import com.ttncrm.attachment.domain.FileAttachmentEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FileAttachmentRepository extends JpaRepository<FileAttachmentEntity, UUID> {

    List<FileAttachmentEntity> findAllByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
            UUID tenantId,
            AttachmentEntityType entityType,
            UUID entityId
    );

    Optional<FileAttachmentEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
