package com.nuhmercado.api.receipt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StoreAliasResolutionServiceTest {

    @Mock
    private StoreItemAliasRepository repository;

    private StoreAliasResolutionService service;
    private UUID storeId;
    private Store store;
    private ProductVariant coffeeVariant;

    @BeforeEach
    void setUp() {
        service = new StoreAliasResolutionService(repository);
        storeId = UUID.randomUUID();
        store = new Store("Coop", "Coop", "12345678000195", "Av. Goiás", "São Caetano do Sul", "SP", null, null);
        CanonicalProduct coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        coffeeVariant = new ProductVariant(
                coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), null
        );
    }

    @Test
    void shouldPrioritizeExactCodeOverDescriptionAndFuzzy() {
        StoreItemAlias exact = new StoreItemAlias(store, "001", "CAFE PILAO", coffeeVariant, BigDecimal.ONE, true);
        when(repository.findByStoreIdAndRawCode(storeId, "001")).thenReturn(Optional.of(exact));

        StoreAliasResolutionService.AliasMatchResult result = service.resolve(storeId, "001", "CAFE PILAO TRAD");

        assertThat(result.matchedByAlias()).isTrue();
        assertThat(result.matchSource()).isEqualTo("EXACT_CODE");
        assertThat(result.variant()).isEqualTo(coffeeVariant);
        verify(repository, never())
                .findFirstByStoreIdAndRawDescriptionIgnoreCaseOrderByVerifiedByUserDescConfidenceDescUpdatedAtDesc(any(), anyString());
        verify(repository, never()).findBestFuzzyMatch(any(), anyString());
    }

    @Test
    void shouldFallbackToFuzzyMatchWhenExactCodeAndDescriptionMiss() {
        StoreItemAlias fuzzy = new StoreItemAlias(
                store, "PIL01", "CAFE PILAO TRADICIONAL 500G", coffeeVariant, BigDecimal.ONE, true
        );
        when(repository.findFirstByStoreIdAndRawDescriptionIgnoreCaseOrderByVerifiedByUserDescConfidenceDescUpdatedAtDesc(
                storeId, "CAFE PILAO TRAD 500G"
        )).thenReturn(Optional.empty());
        when(repository.findBestFuzzyMatch(storeId, "CAFE PILAO TRAD 500G")).thenReturn(Optional.of(fuzzy));

        StoreAliasResolutionService.AliasMatchResult result = service.resolve(storeId, null, "CAFE PILAO TRAD 500G");

        assertThat(result.matchedByAlias()).isTrue();
        assertThat(result.matchSource()).isEqualTo("FUZZY_ALIAS");
        assertThat(result.variant()).isEqualTo(coffeeVariant);
    }

    @Test
    void shouldSkipFuzzySearchForVeryShortDescriptions() {
        when(repository.findFirstByStoreIdAndRawDescriptionIgnoreCaseOrderByVerifiedByUserDescConfidenceDescUpdatedAtDesc(
                storeId, "AB"
        )).thenReturn(Optional.empty());

        StoreAliasResolutionService.AliasMatchResult result = service.resolve(storeId, null, "AB");

        assertThat(result.matchedByAlias()).isFalse();
        assertThat(result.matchSource()).isEqualTo("NONE");
        verify(repository, never()).findBestFuzzyMatch(any(), anyString());
    }
}
