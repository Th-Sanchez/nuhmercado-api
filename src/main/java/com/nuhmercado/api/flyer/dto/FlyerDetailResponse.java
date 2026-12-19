package com.nuhmercado.api.flyer.dto;

import com.nuhmercado.api.flyer.domain.FlyerImport;
import com.nuhmercado.api.flyer.domain.FlyerImportStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record FlyerDetailResponse(
        UUID id,
        UUID storeId,
        String storeName,
        FlyerImportStatus status,
        LocalDate validUntil,
        List<FlyerItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
    public static FlyerDetailResponse from(FlyerImport flyer, List<FlyerItemResponse> items) {
        return new FlyerDetailResponse(
                flyer.getId(),
                flyer.getStore().getId(),
                flyer.getStore().getName(),
                flyer.getStatus(),
                flyer.getValidUntil(),
                items,
                flyer.getCreatedAt(),
                flyer.getUpdatedAt()
        );
    }
}
