package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.util.List;

public record StoreBasketEvaluation(
        Store store,
        BigDecimal itemsSubtotal,
        int totalPendingItems,
        int matchedItemsCount,
        int estimatedItemsCount,
        int unavailableItemsCount,
        BigDecimal coveragePercent,
        boolean eligible,
        List<BasketItemEvaluation> items
) {
}
