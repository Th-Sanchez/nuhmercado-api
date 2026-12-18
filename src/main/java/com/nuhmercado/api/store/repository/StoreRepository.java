package com.nuhmercado.api.store.repository;

import com.nuhmercado.api.store.domain.Store;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreRepository extends JpaRepository<Store, UUID> {

    boolean existsByCnpj(String cnpj);

    Optional<Store> findByCnpj(String cnpj);

    @Query(value = """
            SELECT s.*
            FROM stores s
            WHERE (:activeOnly = FALSE OR s.active = TRUE)
              AND (CAST(:city AS text) IS NULL OR LOWER(s.city) = LOWER(CAST(:city AS text)))
              AND (
                    CAST(:query AS text) IS NULL
                    OR s.name ILIKE '%' || CAST(:query AS text) || '%'
                    OR COALESCE(s.chain_name, '') ILIKE '%' || CAST(:query AS text) || '%'
                    OR similarity(s.name, CAST(:query AS text)) > 0.2
                    OR similarity(COALESCE(s.chain_name, ''), CAST(:query AS text)) > 0.2
                  )
            ORDER BY
                CASE
                    WHEN CAST(:query AS text) IS NULL THEN 0
                    ELSE -GREATEST(
                        similarity(s.name, CAST(:query AS text)),
                        similarity(COALESCE(s.chain_name, ''), CAST(:query AS text))
                    )
                END,
                s.name ASC
            """, nativeQuery = true)
    List<Store> search(
            @Param("query") String query,
            @Param("city") String city,
            @Param("activeOnly") boolean activeOnly
    );
}
