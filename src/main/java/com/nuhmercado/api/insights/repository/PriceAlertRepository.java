package com.nuhmercado.api.insights.repository;

import com.nuhmercado.api.insights.domain.PriceAlert;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, UUID> {

    @Query("""
            SELECT pa
            FROM PriceAlert pa
            JOIN FETCH pa.canonicalProduct
            LEFT JOIN FETCH pa.productVariant
            WHERE pa.userId = :userId
            ORDER BY pa.createdAt DESC
            """)
    List<PriceAlert> findAllWithDetailsByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId);

    @Query("""
            SELECT pa
            FROM PriceAlert pa
            JOIN FETCH pa.canonicalProduct
            LEFT JOIN FETCH pa.productVariant
            WHERE pa.id = :id AND pa.userId = :userId
            """)
    Optional<PriceAlert> findWithDetailsByIdAndUserId(
            @Param("id") UUID id,
            @Param("userId") UUID userId
    );
}
