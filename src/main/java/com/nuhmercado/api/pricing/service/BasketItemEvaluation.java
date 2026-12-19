package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BasketItemEvaluation(
        UUID shoppingListItemId,
        UUID canonicalProductId,
        String canonicalProductName,
        BigDecimal desiredQuantity,
        String desiredUnit,
        BaseUnit baseUnit,
        BigDecimal desiredBaseQuantity,
        PreferenceMode preferenceMode,
        BasketItemPricingStatus status,
        boolean estimated,
        BigDecimal calculatedPrice,
        BigDecimal normalizedUnitPrice,
        UUID matchedVariantId,
        String matchedVariantName,
        String matchedBrand,
        BigDecimal packagePrice,
        boolean promo,
        Instant observedAt,
        Long ageInDays,
        PriceFreshness freshness
) {
}
