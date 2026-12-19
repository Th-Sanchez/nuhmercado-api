package com.nuhmercado.api.pricing.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Oferta comunitária anônima de preço (sem user_id e sem receipt_id).
 */
public record PriceOfferResponse(
        UUID id,
        UUID storeId,
        String storeName,
        String storeCity,
        UUID productVariantId,
        String variantName,
        String brand,
        BigDecimal packageQuantity,
        String packageUnit,
        UUID canonicalProductId,
        String canonicalProductName,
        BaseUnit baseUnit,
        BigDecimal price,
        BigDecimal normalizedUnitPrice,
        boolean promo,
        PriceSource source,
        Instant observedAt,
        long ageInDays,
        PriceFreshness freshness
) {
    public static PriceOfferResponse from(
            PriceObservation observation,
            long ageInDays,
            PriceFreshness freshness
    ) {
        Store store = observation.getStore();
        ProductVariant variant = observation.getProductVariant();
        CanonicalProduct canonical = variant.getCanonicalProduct();
        return new PriceOfferResponse(
                observation.getId(),
                store.getId(),
                store.getName(),
                store.getCity(),
                variant.getId(),
                variant.getVariantName(),
                variant.getBrand(),
                variant.getPackageQuantity(),
                variant.getPackageUnit(),
                canonical.getId(),
                canonical.getName(),
                canonical.getBaseUnit(),
                observation.getPrice(),
                observation.getNormalizedUnitPrice(),
                observation.isPromo(),
                observation.getSource(),
                observation.getObservedAt(),
                ageInDays,
                freshness
        );
    }
}
