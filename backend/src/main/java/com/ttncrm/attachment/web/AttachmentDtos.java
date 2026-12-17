package com.ttncrm.attachment.web;

import com.ttncrm.attachment.domain.AttachmentEntityType;
import java.time.Instant;
import java.util.UUID;

public final class AttachmentDtos {

    private AttachmentDtos() {
    }

    public record AttachmentResponse(
            UUID id,
            AttachmentEntityType entityType,
            UUID entityId,
            String originalFilename,
            String contentType,
            long fileSize,
            UUID uploadedBy,
            Instant createdAt
    ) {
    }
}
