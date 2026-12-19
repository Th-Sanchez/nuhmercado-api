package com.nuhmercado.api.receipt.dto;

import java.util.List;

public record ReceiptHistoryPageResponse(
        List<ReceiptSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
