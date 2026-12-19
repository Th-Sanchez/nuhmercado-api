package com.nuhmercado.api.catalog.repository;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CanonicalProductRepository extends JpaRepository<CanonicalProduct, UUID> {

    boolean existsByNameIgnoreCase(String name);

    @Query(value = """
            SELECT p.*
            FROM canonical_products p
            WHERE (CAST(:category AS text) IS NULL OR LOWER(p.category) = LOWER(CAST(:category AS text)))
              AND (
                    CAST(:query AS text) IS NULL
                    OR p.name ILIKE '%' || CAST(:query AS text) || '%'
                    OR similarity(p.name, CAST(:query AS text)) > 0.15
                    OR word_similarity(CAST(:query AS text), p.name) > 0.30
                  )
            ORDER BY
                CASE
                    WHEN CAST(:query AS text) IS NULL THEN 0
                    ELSE -GREATEST(
                        similarity(p.name, CAST(:query AS text)),
                        word_similarity(CAST(:query AS text), p.name)
                    )
                END,
                p.name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<CanonicalProduct> searchFuzzy(
            @Param("query") String query,
            @Param("category") String category,
            @Param("limit") int limit
    );
}
