package com.nuhmercado.api.shoppinglist.dto;

import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import java.time.Instant;
import java.util.UUID;

public record ShoppingListSummaryResponse(
        UUID id,
        String name,
        ShoppingListStatus status,
        long pendingItemsCount,
        long boughtItemsCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static ShoppingListSummaryResponse from(
            ShoppingList list,
            long pendingItemsCount,
            long boughtItemsCount
    ) {
        return new ShoppingListSummaryResponse(
                list.getId(),
                list.getName(),
                list.getStatus(),
                pendingItemsCount,
                boughtItemsCount,
                list.getCreatedAt(),
                list.getUpdatedAt()
        );
    }
}
