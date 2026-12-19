package com.nuhmercado.api.receipt.dto;

import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptSourceType;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReceiptDetailResponse(
        UUID id,
        UUID storeId,
        String storeName,
        String storeCnpj,
        String accessKey,
        Instant purchasedAt,
        BigDecimal totalAmount,
        ReceiptSourceType sourceType,
        ReceiptStatus status,
        String failureReason,
        List<ReceiptItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
    public static ReceiptDetailResponse from(Receipt receipt, List<ReceiptItemResponse> items) {
        Store store = receipt.getStore();
        return new ReceiptDetailResponse(
                receipt.getId(),
                store != null ? store.getId() : null,
                store != null ? store.getName() : null,
                store != null ? store.getCnpj() : null,
                receipt.getAccessKey(),
                receipt.getPurchasedAt(),
                receipt.getTotalAmount(),
                receipt.getSourceType(),
                receipt.getStatus(),
                receipt.getFailureReason(),
                items,
                receipt.getCreatedAt(),
                receipt.getUpdatedAt()
        );
    }
}
