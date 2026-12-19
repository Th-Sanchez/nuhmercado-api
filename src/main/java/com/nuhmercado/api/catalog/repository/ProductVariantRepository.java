package com.nuhmercado.api.catalog.repository;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

    boolean existsByEan(String ean);

    Optional<ProductVariant> findByEan(String ean);

    @Query("SELECT v FROM ProductVariant v JOIN FETCH v.canonicalProduct WHERE v.ean = :ean")
    Optional<ProductVariant> findWithCanonicalProductByEan(@Param("ean") String ean);

    List<ProductVariant> findAllByCanonicalProductIdOrderByBrandAscVariantNameAsc(UUID canonicalProductId);

    @Query(value = """
            SELECT v.*
            FROM product_variants v
            WHERE (CAST(:canonicalProductId AS uuid) IS NULL OR v.canonical_product_id = CAST(:canonicalProductId AS uuid))
              AND (CAST(:ean AS text) IS NULL OR v.ean = CAST(:ean AS text))
              AND (
                    CAST(:query AS text) IS NULL
                    OR v.variant_name ILIKE '%' || CAST(:query AS text) || '%'
                    OR v.brand ILIKE '%' || CAST(:query AS text) || '%'
                    OR similarity(v.variant_name, CAST(:query AS text)) > 0.15
                    OR similarity(v.brand, CAST(:query AS text)) > 0.20
                    OR word_similarity(CAST(:query AS text), v.variant_name) > 0.30
                  )
            ORDER BY
                CASE
                    WHEN CAST(:query AS text) IS NULL THEN 0
                    ELSE -GREATEST(
                        similarity(v.variant_name, CAST(:query AS text)),
                        similarity(v.brand, CAST(:query AS text)),
                        word_similarity(CAST(:query AS text), v.variant_name)
                    )
                END,
                v.brand ASC,
                v.variant_name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<ProductVariant> searchFuzzy(
            @Param("query") String query,
            @Param("canonicalProductId") UUID canonicalProductId,
            @Param("ean") String ean,
            @Param("limit") int limit
    );
}
