package com.nuhmercado.api.pricing.repository;

import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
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
}
