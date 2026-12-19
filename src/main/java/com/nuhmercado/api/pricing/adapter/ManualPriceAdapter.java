package com.nuhmercado.api.pricing.adapter;

import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.port.PriceSourceAdapter;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ManualPriceAdapter implements PriceSourceAdapter<ManualPriceObservationRequest> {

    @Override
    public PriceSource sourceType() {
        return PriceSource.MANUAL;
    }

    @Override
    public List<NormalizedPriceInput> extractObservations(ManualPriceObservationRequest request) {
        Instant observedAt = request.observedAt() != null ? request.observedAt() : Instant.now();
        return List.of(new NormalizedPriceInput(
                request.storeId(),
                request.productVariantId(),
                null,
                request.price(),
                request.promo(),
                PriceSource.MANUAL,
                observedAt
        ));
    }
}
