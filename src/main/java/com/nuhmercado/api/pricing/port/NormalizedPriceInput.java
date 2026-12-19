package com.nuhmercado.api.pricing.port;

import com.nuhmercado.api.pricing.domain.PriceSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Representação normalizada de um preço observado, independente da fonte de origem.
 */
public record NormalizedPriceInput(
        UUID storeId,
        UUID productVariantId,
        UUID receiptId,
        BigDecimal effectivePrice,
        boolean promo,
        PriceSource source,
        Instant observedAt
) {
}
