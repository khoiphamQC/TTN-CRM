package com.ttncrm.crm.persistence;

import com.ttncrm.crm.domain.ContactEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<ContactEntity, UUID> {
    List<ContactEntity> findAllByAccountIdAndDeletedAtIsNullOrderByPrimaryDescCreatedAtAsc(UUID accountId);
}
