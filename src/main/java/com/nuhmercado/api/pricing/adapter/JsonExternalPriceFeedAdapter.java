package com.nuhmercado.api.pricing.adapter;

import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.port.ExternalPriceFeedAdapter;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class JsonExternalPriceFeedAdapter
        implements ExternalPriceFeedAdapter<JsonExternalPriceFeedAdapter.ResolvedFeedBatch> {

    @Override
    public String feedName() {
        return "JSON_STANDARD_FEED";
    }

    @Override
    public List<NormalizedPriceInput> extractObservations(ResolvedFeedBatch batch) {
        if (batch == null || batch.items() == null || batch.items().isEmpty()) {
            return List.of();
        }
        Instant fallbackTime = Instant.now();
        return batch.items().stream()
                .map(item -> new NormalizedPriceInput(
                        batch.storeId(),
                        item.productVariantId(),
                        null,
                        item.price(),
                        item.promo(),
                        PriceSource.EXTERNAL_API,
                        item.observedAt() != null ? item.observedAt() : fallbackTime
                ))
                .toList();
    }

    public record ResolvedFeedBatch(
            UUID storeId,
            List<ResolvedFeedItem> items
    ) {
    }

    public record ResolvedFeedItem(
            UUID productVariantId,
            BigDecimal price,
            boolean promo,
            Instant observedAt
    ) {
    }
}
