package com.nuhmercado.api.receipt.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ExtractedReceiptData(
        String storeName,
        String storeCnpj,
        Instant purchasedAt,
        BigDecimal totalAmount,
        List<ExtractedReceiptItem> items,
        Map<String, Object> rawPayload
) {
    public record ExtractedReceiptItem(
            String rawCode,
            String rawDescription,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal discount,
            BigDecimal totalPrice
    ) {
    }
}
