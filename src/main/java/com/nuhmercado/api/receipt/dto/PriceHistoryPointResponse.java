package com.nuhmercado.api.receipt.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceHistoryPointResponse(
        Instant observedAt,
        String storeName,
        String variantName,
        BigDecimal packagePrice,
        BigDecimal normalizedUnitPrice,
        boolean promo
) {
}
