package com.nuhmercado.api.receipt.service;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class StoreAliasResolutionService {

    private static final int MIN_FUZZY_DESCRIPTION_LENGTH = 3;

    private final StoreItemAliasRepository storeItemAliasRepository;

    public StoreAliasResolutionService(StoreItemAliasRepository storeItemAliasRepository) {
        this.storeItemAliasRepository = storeItemAliasRepository;
    }

    public AliasMatchResult resolve(UUID storeId, String rawCode, String rawDescription) {
        if (storeId == null) {
            return AliasMatchResult.none();
        }

        String code = normalizeNullable(rawCode);
        if (code != null) {
            Optional<StoreItemAlias> byCode = storeItemAliasRepository.findByStoreIdAndRawCode(storeId, code);
            if (byCode.isPresent()) {
                return new AliasMatchResult(byCode.get().getProductVariant(), true, "EXACT_CODE");
            }
        }

        String description = normalizeNullable(rawDescription);
        if (description != null) {
            Optional<StoreItemAlias> byDescription = storeItemAliasRepository
                    .findFirstByStoreIdAndRawDescriptionIgnoreCaseOrderByVerifiedByUserDescConfidenceDescUpdatedAtDesc(
                            storeId, description
                    );
            if (byDescription.isPresent()) {
                return new AliasMatchResult(byDescription.get().getProductVariant(), true, "EXACT_DESCRIPTION");
            }

            if (description.length() >= MIN_FUZZY_DESCRIPTION_LENGTH) {
                Optional<StoreItemAlias> byFuzzy = storeItemAliasRepository.findBestFuzzyMatch(storeId, description);
                if (byFuzzy.isPresent()) {
                    return new AliasMatchResult(byFuzzy.get().getProductVariant(), true, "FUZZY_ALIAS");
                }
            }
        }

        return AliasMatchResult.none();
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public record AliasMatchResult(ProductVariant variant, boolean matchedByAlias, String matchSource) {
        public static AliasMatchResult none() {
            return new AliasMatchResult(null, false, "NONE");
        }
    }
}
