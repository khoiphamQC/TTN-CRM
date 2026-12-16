package com.ttncrm.tenancy.persistence;

import com.ttncrm.tenancy.domain.TenantEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRepository extends JpaRepository<TenantEntity, UUID> {
    boolean existsBySlug(String slug);
}
