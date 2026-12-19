package com.nuhmercado.api.shoppinglist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateShoppingListRequest(
        @NotBlank(message = "Nome da lista é obrigatório.")
        @Size(min = 2, max = 120, message = "Nome da lista deve ter entre 2 e 120 caracteres.")
        String name
) {
}
