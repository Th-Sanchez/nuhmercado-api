package com.nuhmercado.api.store.dto;

import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StoreResponse(
        UUID id,
        String name,
        String chainName,
        String cnpj,
        String address,
        String city,
        String state,
        BigDecimal latitude,
        BigDecimal longitude,
        boolean active,
        BigDecimal distanceKm,
        Integer estimatedTravelMinutes,
        BigDecimal averageRating,
        long ratingsCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static StoreResponse from(Store store) {
        return from(store, null, null, null, 0L);
    }

    public static StoreResponse from(Store store, BigDecimal distanceKm, Integer estimatedTravelMinutes) {
        return from(store, distanceKm, estimatedTravelMinutes, null, 0L);
    }

    public static StoreResponse from(
            Store store,
            BigDecimal distanceKm,
            Integer estimatedTravelMinutes,
            BigDecimal averageRating,
            long ratingsCount
    ) {
        return new StoreResponse(
                store.getId(),
                store.getName(),
                store.getChainName(),
                store.getCnpj(),
                store.getAddress(),
                store.getCity(),
                store.getState(),
                store.getLatitude(),
                store.getLongitude(),
                store.isActive(),
                distanceKm,
                estimatedTravelMinutes,
                averageRating,
                ratingsCount,
                store.getCreatedAt(),
                store.getUpdatedAt()
        );
    }
}
