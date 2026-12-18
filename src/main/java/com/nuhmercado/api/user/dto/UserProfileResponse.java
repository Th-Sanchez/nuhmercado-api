package com.nuhmercado.api.user.dto;

import com.nuhmercado.api.user.domain.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String name,
        String email,
        BigDecimal defaultLatitude,
        BigDecimal defaultLongitude,
        BigDecimal costPerKm,
        BigDecimal timePenaltyPerMin,
        BigDecimal maxRadiusKm,
        BigDecimal minSplitSavings,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getDefaultLatitude(),
                user.getDefaultLongitude(),
                user.getCostPerKm(),
                user.getTimePenaltyPerMin(),
                user.getMaxRadiusKm(),
                user.getMinSplitSavings(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
