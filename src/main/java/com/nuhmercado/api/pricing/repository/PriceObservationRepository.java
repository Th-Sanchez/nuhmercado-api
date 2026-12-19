package com.nuhmercado.api.pricing.repository;

import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceObservationRepository extends JpaRepository<PriceObservation, UUID> {

    Optional<PriceObservation> findFirstByStoreIdAndProductVariantIdOrderByObservedAtDesc(
            UUID storeId,
            UUID productVariantId
    );

    List<PriceObservation> findAllByProductVariantIdOrderByObservedAtDesc(UUID productVariantId);

    @Query("""
            SELECT po
            FROM PriceObservation po
            JOIN FETCH po.store s
            JOIN FETCH po.productVariant pv
            JOIN FETCH pv.canonicalProduct cp
            JOIN Receipt r ON r.id = po.receiptId
            WHERE r.userId = :userId
              AND r.status = :status
            ORDER BY po.observedAt DESC, po.createdAt DESC
            """)
    List<PriceObservation> findConfirmedObservationsByUserId(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status
    );

    @Query("""
            SELECT po
            FROM PriceObservation po
            JOIN FETCH po.store s
            JOIN FETCH po.productVariant pv
            JOIN FETCH pv.canonicalProduct cp
            JOIN Receipt r ON r.id = po.receiptId
            WHERE r.userId = :userId
              AND r.status = :status
              AND cp.id = :canonicalProductId
            ORDER BY po.observedAt DESC, po.createdAt DESC
            """)
    List<PriceObservation> findConfirmedObservationsByUserIdAndCanonicalProductId(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status,
            @Param("canonicalProductId") UUID canonicalProductId
    );

    @Query(value = """
            SELECT sub.id
            FROM (
                SELECT DISTINCT ON (po.store_id, po.product_variant_id) po.id
                FROM price_observations po
                JOIN product_variants pv ON pv.id = po.product_variant_id
                JOIN stores s ON s.id = po.store_id
                WHERE pv.canonical_product_id = :canonicalProductId
                  AND s.active = TRUE
                  AND po.observed_at >= :cutoff
                ORDER BY po.store_id, po.product_variant_id, po.observed_at DESC, po.created_at DESC
            ) sub
            """, nativeQuery = true)
    List<UUID> findLatestObservationIdsByCanonicalProductId(
            @Param("canonicalProductId") UUID canonicalProductId,
            @Param("cutoff") Instant cutoff
    );

    @Query(value = """
            SELECT sub.id
            FROM (
                SELECT DISTINCT ON (po.store_id, po.product_variant_id) po.id
                FROM price_observations po
                JOIN product_variants pv ON pv.id = po.product_variant_id
                JOIN stores s ON s.id = po.store_id
                WHERE po.store_id IN (:storeIds)
                  AND pv.canonical_product_id IN (:canonicalProductIds)
                  AND s.active = TRUE
                  AND po.observed_at >= :cutoff
                ORDER BY po.store_id, po.product_variant_id, po.observed_at DESC, po.created_at DESC
            ) sub
            """, nativeQuery = true)
    List<UUID> findLatestObservationIdsByStoreIdsAndCanonicalProductIds(
            @Param("storeIds") Collection<UUID> storeIds,
            @Param("canonicalProductIds") Collection<UUID> canonicalProductIds,
            @Param("cutoff") Instant cutoff
    );

    @Query("""
            SELECT po
            FROM PriceObservation po
            JOIN FETCH po.store s
            JOIN FETCH po.productVariant pv
            JOIN FETCH pv.canonicalProduct cp
            WHERE po.id IN :ids
            """)
    List<PriceObservation> findAllWithDetailsByIdIn(@Param("ids") Collection<UUID> ids);
}
