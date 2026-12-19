package com.nuhmercado.api.receipt.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConfirmReceiptRequest(
        @NotNull(message = "Mercado é obrigatório para confirmar a notinha.")
        UUID storeId,

        Instant purchasedAt,

        @DecimalMin(value = "0.00", message = "Total da notinha não pode ser negativo.")
        BigDecimal totalAmount,

        UUID shoppingListId,

        Boolean autoCheckList,

        @NotEmpty(message = "Informe pelo menos um item da notinha.")
        @Valid
        List<ConfirmReceiptItemRequest> items
) {
    public boolean shouldAutoCheckList() {
        return autoCheckList == null || autoCheckList;
    }
}
