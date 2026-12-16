package com.ttncrm.crm.persistence;

import com.ttncrm.crm.domain.AccountEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<AccountEntity, UUID> {
    List<AccountEntity> findAllByDeletedAtIsNullOrderByCreatedAtDesc();
    Optional<AccountEntity> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);
    Optional<AccountEntity> findByTenantIdAndNameIgnoreCaseAndDeletedAtIsNull(UUID tenantId, String name);
}
