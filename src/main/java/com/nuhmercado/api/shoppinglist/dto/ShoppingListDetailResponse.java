package com.nuhmercado.api.shoppinglist.dto;

import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ShoppingListDetailResponse(
        UUID id,
        String name,
        ShoppingListStatus status,
        List<ShoppingListItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
    public static ShoppingListDetailResponse from(
            ShoppingList list,
            List<ShoppingListItemResponse> items
    ) {
        return new ShoppingListDetailResponse(
                list.getId(),
                list.getName(),
                list.getStatus(),
                items,
                list.getCreatedAt(),
                list.getUpdatedAt()
        );
    }
}
