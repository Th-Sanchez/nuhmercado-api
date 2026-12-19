package com.nuhmercado.api.shoppinglist.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ShoppingListItemResponse(
        UUID id,
        UUID shoppingListId,
        UUID canonicalProductId,
        String canonicalProductName,
        String category,
        BaseUnit baseUnit,
        BigDecimal desiredQuantity,
        String desiredUnit,
        PreferenceMode preferenceMode,
        List<String> preferredBrands,
        UUID preferredVariantId,
        String preferredVariantName,
        String preferredVariantBrand,
        ShoppingListItemStatus status,
        Instant boughtAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static ShoppingListItemResponse from(ShoppingListItem item) {
        ProductVariant variant = item.getPreferredVariant();
        return new ShoppingListItemResponse(
                item.getId(),
                item.getShoppingList().getId(),
                item.getCanonicalProduct().getId(),
                item.getCanonicalProduct().getName(),
                item.getCanonicalProduct().getCategory(),
                item.getCanonicalProduct().getBaseUnit(),
                item.getDesiredQuantity(),
                item.getDesiredUnit(),
                item.getPreferenceMode(),
                List.copyOf(item.getPreferredBrands()),
                variant != null ? variant.getId() : null,
                variant != null ? variant.getVariantName() : null,
                variant != null ? variant.getBrand() : null,
                item.getStatus(),
                item.getBoughtAt(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
