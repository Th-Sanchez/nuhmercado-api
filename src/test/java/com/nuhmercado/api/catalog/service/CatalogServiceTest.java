package com.nuhmercado.api.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.dto.CreateCanonicalProductRequest;
import com.nuhmercado.api.catalog.dto.CreateProductVariantRequest;
import com.nuhmercado.api.catalog.dto.EanLookupResponse;
import com.nuhmercado.api.catalog.dto.ExternalProductSuggestionResponse;
import com.nuhmercado.api.catalog.dto.ProductVariantResponse;
import com.nuhmercado.api.catalog.external.ExternalEanLookupClient;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.shared.error.ConflictException;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private CanonicalProductRepository canonicalProductRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private ExternalEanLookupClient externalEanLookupClient;

    private CatalogService catalogService;

    @BeforeEach
    void setUp() {
        catalogService = new CatalogService(
                canonicalProductRepository,
                productVariantRepository,
                new UnitConversionService(),
                externalEanLookupClient
        );
    }

    @Test
    void shouldRejectDuplicateCanonicalProductName() {
        when(canonicalProductRepository.existsByNameIgnoreCase("Arroz Branco Tipo 1")).thenReturn(true);

        assertThatThrownBy(() -> catalogService.createProduct(
                new CreateCanonicalProductRequest("Arroz Branco Tipo 1", "Mercearia", BaseUnit.KG)
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldCreateVariantWithConvertedBaseQuantity() {
        CanonicalProduct product = new CanonicalProduct("Café Torrado e Moído", "Mercearia", BaseUnit.KG);
        UUID productId = UUID.randomUUID();
        ReflectionTestUtils.setField(product, "id", productId);

        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productVariantRepository.existsByEan("7896005800010")).thenReturn(false);
        when(productVariantRepository.save(any(ProductVariant.class))).thenAnswer(invocation -> {
            ProductVariant saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        ProductVariantResponse response = catalogService.createVariant(
                productId,
                new CreateProductVariantRequest(
                        "Pilão",
                        "Café Pilão Extraforte 500g",
                        new BigDecimal("500"),
                        "g",
                        "7896005800010"
                )
        );

        assertThat(response.baseQuantity()).isEqualByComparingTo("0.5000");
        assertThat(response.packageUnit()).isEqualTo("g");
        assertThat(response.ean()).isEqualTo("7896005800010");
    }

    @Test
    void shouldRejectDuplicateEan() {
        CanonicalProduct product = new CanonicalProduct("Café Torrado e Moído", "Mercearia", BaseUnit.KG);
        UUID productId = UUID.randomUUID();
        ReflectionTestUtils.setField(product, "id", productId);

        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productVariantRepository.existsByEan("7896005800010")).thenReturn(true);

        assertThatThrownBy(() -> catalogService.createVariant(
                productId,
                new CreateProductVariantRequest(
                        "Pilão",
                        "Café Pilão 500g",
                        new BigDecimal("500"),
                        "g",
                        "7896005800010"
                )
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRejectInvalidEanFormat() {
        CanonicalProduct product = new CanonicalProduct("Café Torrado e Moído", "Mercearia", BaseUnit.KG);
        UUID productId = UUID.randomUUID();
        ReflectionTestUtils.setField(product, "id", productId);

        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> catalogService.createVariant(
                productId,
                new CreateProductVariantRequest(
                        "Pilão",
                        "Café Pilão 500g",
                        new BigDecimal("500"),
                        "g",
                        "123"
                )
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnLocalVariantByEanWithoutCallingExternalLookup() {
        CanonicalProduct product = new CanonicalProduct("Café Torrado e Moído", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        ProductVariant variant = new ProductVariant(
                product, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), "7896005800010"
        );
        ReflectionTestUtils.setField(variant, "id", UUID.randomUUID());

        when(productVariantRepository.findWithCanonicalProductByEan("7896005800010"))
                .thenReturn(Optional.of(variant));

        EanLookupResponse response = catalogService.lookupByEan("789.6005.8000-10");

        assertThat(response.foundLocally()).isTrue();
        assertThat(response.ean()).isEqualTo("7896005800010");
        assertThat(response.variant().brand()).isEqualTo("Pilão");
        assertThat(response.canonicalProductName()).isEqualTo("Café Torrado e Moído");
        assertThat(response.externalSuggestion()).isNull();
        verifyNoInteractions(externalEanLookupClient);
    }

    @Test
    void shouldFallbackToExternalSuggestionWhenEanNotFoundLocally() {
        when(productVariantRepository.findWithCanonicalProductByEan("7891000100103"))
                .thenReturn(Optional.empty());
        when(externalEanLookupClient.lookupByEan("7891000100103"))
                .thenReturn(Optional.of(new ExternalProductSuggestionResponse(
                        "OPEN_FOOD_FACTS",
                        "Leite Condensado Moça 395g",
                        "Nestlé",
                        new BigDecimal("395"),
                        "g",
                        "Mercearia"
                )));

        EanLookupResponse response = catalogService.lookupByEan("7891000100103");

        assertThat(response.foundLocally()).isFalse();
        assertThat(response.variant()).isNull();
        assertThat(response.externalSuggestion()).isNotNull();
        assertThat(response.externalSuggestion().brand()).isEqualTo("Nestlé");
        assertThat(response.externalSuggestion().packageQuantity()).isEqualByComparingTo("395");
    }

    @Test
    void shouldReturnEmptySuggestionWhenExternalLookupUnavailable() {
        when(productVariantRepository.findWithCanonicalProductByEan("7891234567895"))
                .thenReturn(Optional.empty());
        when(externalEanLookupClient.lookupByEan("7891234567895"))
                .thenReturn(Optional.empty());

        EanLookupResponse response = catalogService.lookupByEan("7891234567895");

        assertThat(response.foundLocally()).isFalse();
        assertThat(response.externalSuggestion()).isNull();
    }

    @Test
    void shouldRejectInvalidEanInLookup() {
        assertThatThrownBy(() -> catalogService.lookupByEan("abc"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
