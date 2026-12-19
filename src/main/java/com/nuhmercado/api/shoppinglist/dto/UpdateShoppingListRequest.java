package com.nuhmercado.api.shoppinglist.dto;

import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import jakarta.validation.constraints.Size;

public record UpdateShoppingListRequest(
        @Size(min = 2, max = 120, message = "Nome da lista deve ter entre 2 e 120 caracteres.")
        String name,

        ShoppingListStatus status
) {
}
