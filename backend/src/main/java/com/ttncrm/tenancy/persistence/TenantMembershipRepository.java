package com.ttncrm.tenancy.persistence;

import com.ttncrm.tenancy.domain.TenantMembershipEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantMembershipRepository extends JpaRepository<TenantMembershipEntity, UUID> {
}
