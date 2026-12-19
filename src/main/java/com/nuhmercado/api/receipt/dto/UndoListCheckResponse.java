package com.nuhmercado.api.receipt.dto;

import java.util.List;
import java.util.UUID;

public record UndoListCheckResponse(
        int revertedCount,
        List<UUID> revertedItemIds
) {
}
