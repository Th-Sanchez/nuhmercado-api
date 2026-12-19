package com.nuhmercado.api.receipt.dto;

import java.util.UUID;

public record AutoCheckedItemResponse(
        UUID shoppingListItemId,
        String canonicalProductName,
        String matchedVariantName,
        String matchType,
        boolean differentBrandWarning
) {
}
