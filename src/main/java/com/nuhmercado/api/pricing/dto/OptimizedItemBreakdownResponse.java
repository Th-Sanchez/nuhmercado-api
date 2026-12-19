package com.nuhmercado.api.pricing.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.service.BasketItemEvaluation;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OptimizedItemBreakdownResponse(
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
    public static OptimizedItemBreakdownResponse from(BasketItemEvaluation eval) {
        return new OptimizedItemBreakdownResponse(
                eval.shoppingListItemId(),
                eval.canonicalProductId(),
                eval.canonicalProductName(),
                eval.desiredQuantity(),
                eval.desiredUnit(),
                eval.baseUnit(),
                eval.desiredBaseQuantity(),
                eval.preferenceMode(),
                eval.status(),
                eval.estimated(),
                eval.calculatedPrice(),
                eval.normalizedUnitPrice(),
                eval.matchedVariantId(),
                eval.matchedVariantName(),
                eval.matchedBrand(),
                eval.packagePrice(),
                eval.promo(),
                eval.observedAt(),
                eval.ageInDays(),
                eval.freshness()
        );
    }
}
