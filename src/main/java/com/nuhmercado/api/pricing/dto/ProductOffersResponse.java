package com.nuhmercado.api.pricing.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductOffersResponse(
        UUID canonicalProductId,
        String canonicalProductName,
        BaseUnit baseUnit,
        int offersCount,
        BigDecimal lowestNormalizedPrice,
        List<PriceOfferResponse> offers
) {
}
