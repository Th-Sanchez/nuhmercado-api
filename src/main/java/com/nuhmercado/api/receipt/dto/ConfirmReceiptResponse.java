package com.nuhmercado.api.receipt.dto;

import java.util.List;
import java.util.UUID;

public record ConfirmReceiptResponse(
        ReceiptDetailResponse receipt,
        int priceObservationsCreated,
        int aliasesLearned,
        UUID checkedShoppingListId,
        List<AutoCheckedItemResponse> autoCheckedItems
) {
}
