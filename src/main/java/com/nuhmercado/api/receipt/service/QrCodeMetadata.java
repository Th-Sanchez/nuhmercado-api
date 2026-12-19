package com.nuhmercado.api.receipt.service;

import java.math.BigDecimal;
import java.time.Instant;

public record QrCodeMetadata(
        String accessKey,
        String cnpj,
        Instant purchasedAt,
        BigDecimal totalAmount
) {
    public static QrCodeMetadata empty() {
        return new QrCodeMetadata(null, null, null, null);
    }

    public boolean hasAccessKey() {
        return accessKey != null && !accessKey.isBlank();
    }
}
