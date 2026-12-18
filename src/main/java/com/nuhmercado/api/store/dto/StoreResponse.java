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
        Instant createdAt,
        Instant updatedAt
) {
    public static StoreResponse from(Store store) {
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
                store.getCreatedAt(),
                store.getUpdatedAt()
        );
    }
}
