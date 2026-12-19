package com.nuhmercado.api.receipt.repository;

import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreItemAliasRepository extends JpaRepository<StoreItemAlias, UUID> {

    Optional<StoreItemAlias> findByStoreIdAndRawCode(UUID storeId, String rawCode);

    Optional<StoreItemAlias> findByStoreIdAndRawDescriptionIgnoreCase(UUID storeId, String rawDescription);

    Optional<StoreItemAlias> findFirstByStoreIdAndRawDescriptionIgnoreCaseOrderByVerifiedByUserDescConfidenceDescUpdatedAtDesc(
            UUID storeId,
            String rawDescription
    );

    @Query(value = """
            SELECT a.*
            FROM store_item_aliases a
            WHERE a.store_id = :storeId
              AND GREATEST(
                    similarity(LOWER(a.raw_description), LOWER(CAST(:rawDescription AS text))),
                    word_similarity(LOWER(CAST(:rawDescription AS text)), LOWER(a.raw_description))
                  ) >= 0.45
            ORDER BY
                a.verified_by_user DESC,
                GREATEST(
                    similarity(LOWER(a.raw_description), LOWER(CAST(:rawDescription AS text))),
                    word_similarity(LOWER(CAST(:rawDescription AS text)), LOWER(a.raw_description))
                ) DESC,
                a.confidence DESC,
                a.updated_at DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<StoreItemAlias> findBestFuzzyMatch(
            @Param("storeId") UUID storeId,
            @Param("rawDescription") String rawDescription
    );
}
