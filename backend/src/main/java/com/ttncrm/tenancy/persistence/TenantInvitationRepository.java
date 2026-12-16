package com.ttncrm.tenancy.persistence;

import com.ttncrm.tenancy.domain.TenantInvitationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantInvitationRepository extends JpaRepository<TenantInvitationEntity, UUID> {
    List<TenantInvitationEntity> findAllByTenantIdAndAcceptedAtIsNullOrderByCreatedAtDesc(UUID tenantId);
    Optional<TenantInvitationEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
