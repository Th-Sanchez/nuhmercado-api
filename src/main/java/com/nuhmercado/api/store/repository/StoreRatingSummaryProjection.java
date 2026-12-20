package com.nuhmercado.api.store.repository;

import java.util.UUID;

public interface StoreRatingSummaryProjection {

    UUID getStoreId();

    long getRatingsCount();

    Double getAverageRating();

    Double getAverageCleanliness();

    Double getAverageInfrastructure();

    Double getAverageProductQuality();

    Double getAverageServiceCheckout();
}
