package com.nuhmercado.api.catalog.dto;

public record EanLookupResponse(
        String ean,
        boolean foundLocally,
        ProductVariantResponse variant,
        String canonicalProductName,
        ExternalProductSuggestionResponse externalSuggestion
) {
}
