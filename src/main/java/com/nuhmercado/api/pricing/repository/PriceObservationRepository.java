package com.nuhmercado.api.pricing.repository;

import com.nuhmercado.api.pricing.domain.PriceObservation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceObservationRepository extends JpaRepository<PriceObservation, UUID> {

    Optional<PriceObservation> findFirstByStoreIdAndProductVariantIdOrderByObservedAtDesc(
            UUID storeId,
            UUID productVariantId
    );

    List<PriceObservation> findAllByProductVariantIdOrderByObservedAtDesc(UUID productVariantId);
}
