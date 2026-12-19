package com.nuhmercado.api.pricing.adapter;

import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.port.PriceSourceAdapter;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class FlyerOcrAdapter implements PriceSourceAdapter<FlyerOcrAdapter.FlyerBatchPayload> {

    @Override
    public PriceSource sourceType() {
        return PriceSource.FLYER_OCR;
    }

    @Override
    public List<NormalizedPriceInput> extractObservations(FlyerBatchPayload payload) {
        if (payload == null || payload.items() == null || payload.items().isEmpty()) {
            return List.of();
        }
        Instant observedAt = payload.observedAt() != null ? payload.observedAt() : Instant.now();
        return payload.items().stream()
                .filter(item -> item.productVariantId() != null && item.promoPrice() != null)
                .map(item -> new NormalizedPriceInput(
                        payload.storeId(),
                        item.productVariantId(),
                        null,
                        item.promoPrice(),
                        true,
                        PriceSource.FLYER_OCR,
                        observedAt
                ))
                .toList();
    }

    public record FlyerBatchPayload(
            UUID storeId,
            Instant observedAt,
            List<FlyerOfferEntry> items
    ) {
    }

    public record FlyerOfferEntry(
            UUID productVariantId,
            BigDecimal promoPrice
    ) {
    }
}
