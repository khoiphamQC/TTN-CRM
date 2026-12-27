package com.ttncrm.integration.persistence;

import com.ttncrm.integration.domain.WebhookDeliveryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDeliveryEntity, UUID> {
    List<WebhookDeliveryEntity> findTop50ByOrderByDeliveredAtDesc();
}
