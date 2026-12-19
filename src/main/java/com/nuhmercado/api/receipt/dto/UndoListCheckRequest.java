package com.nuhmercado.api.receipt.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record UndoListCheckRequest(
        @NotNull(message = "ID da lista de compras é obrigatório.")
        UUID shoppingListId,

        @NotEmpty(message = "Informe pelo menos um item para desfazer a baixa.")
        List<UUID> itemIds
) {
}
