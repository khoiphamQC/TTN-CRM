package com.ttncrm.commercial.persistence;

import com.ttncrm.commercial.domain.QuotationItemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuotationItemRepository extends JpaRepository<QuotationItemEntity, UUID> {
    List<QuotationItemEntity> findAllByQuotationIdOrderByPositionAsc(UUID quotationId);

    void deleteAllByQuotationId(UUID quotationId);
}
