package com.nuhmercado.api.receipt.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductPriceHistoryDetailResponse(
        UUID canonicalProductId,
        String canonicalProductName,
        BaseUnit baseUnit,
        BigDecimal latestNormalizedPrice,
        BigDecimal previousNormalizedPrice,
        BigDecimal variationPercent,
        List<PriceHistoryPointResponse> points
) {
}
