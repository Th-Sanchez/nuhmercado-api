package com.nuhmercado.api.store.repository;

import com.nuhmercado.api.store.domain.StoreReview;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreReviewRepository extends JpaRepository<StoreReview, UUID> {

    Optional<StoreReview> findByStoreIdAndUserId(UUID storeId, UUID userId);

    @Query("""
            SELECT r
            FROM StoreReview r
            JOIN FETCH r.user
            WHERE r.store.id = :storeId
            ORDER BY r.updatedAt DESC
            """)
    List<StoreReview> findAllWithUserByStoreIdOrderByUpdatedAtDesc(@Param("storeId") UUID storeId);

    @Query("""
            SELECT
                r.store.id AS storeId,
                COUNT(r) AS ratingsCount,
                AVG(CAST(r.overallRating AS double)) AS averageRating,
                AVG(CAST(r.cleanlinessRating AS double)) AS averageCleanliness,
                AVG(CAST(r.infrastructureRating AS double)) AS averageInfrastructure,
                AVG(CAST(r.productQualityRating AS double)) AS averageProductQuality,
                AVG(CAST(r.serviceCheckoutRating AS double)) AS averageServiceCheckout
            FROM StoreReview r
            WHERE r.store.id IN :storeIds
            GROUP BY r.store.id
            """)
    List<StoreRatingSummaryProjection> summarizeByStoreIds(@Param("storeIds") Collection<UUID> storeIds);
}
