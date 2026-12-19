package com.nuhmercado.api.catalog.service;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.dto.CanonicalProductDetailResponse;
import com.nuhmercado.api.catalog.dto.CanonicalProductResponse;
import com.nuhmercado.api.catalog.dto.CreateCanonicalProductRequest;
import com.nuhmercado.api.catalog.dto.CreateProductVariantRequest;
import com.nuhmercado.api.catalog.dto.EanLookupResponse;
import com.nuhmercado.api.catalog.dto.ExternalProductSuggestionResponse;
import com.nuhmercado.api.catalog.dto.ProductVariantResponse;
import com.nuhmercado.api.catalog.external.ExternalEanLookupClient;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private static final int MAX_LIMIT = 100;

    private final CanonicalProductRepository canonicalProductRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UnitConversionService unitConversionService;
    private final ExternalEanLookupClient externalEanLookupClient;

    @Autowired
    public CatalogService(
            CanonicalProductRepository canonicalProductRepository,
            ProductVariantRepository productVariantRepository,
            UnitConversionService unitConversionService,
            ExternalEanLookupClient externalEanLookupClient
    ) {
        this.canonicalProductRepository = canonicalProductRepository;
        this.productVariantRepository = productVariantRepository;
        this.unitConversionService = unitConversionService;
        this.externalEanLookupClient = externalEanLookupClient;
    }

    public CatalogService(
            CanonicalProductRepository canonicalProductRepository,
            ProductVariantRepository productVariantRepository,
            UnitConversionService unitConversionService
    ) {
        this(canonicalProductRepository, productVariantRepository, unitConversionService, ean -> Optional.empty());
    }

    @Transactional(readOnly = true)
    public List<CanonicalProductResponse> searchProducts(String query, String category, int limit) {
        int safeLimit = clampLimit(limit);
        return canonicalProductRepository.searchFuzzy(
                        normalizeNullable(query),
                        normalizeNullable(category),
                        safeLimit
                )
                .stream()
                .map(CanonicalProductResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CanonicalProductDetailResponse getProductDetail(UUID id) {
        CanonicalProduct product = findCanonicalProductOrThrow(id);
        List<ProductVariantResponse> variants = productVariantRepository
                .findAllByCanonicalProductIdOrderByBrandAscVariantNameAsc(id)
                .stream()
                .map(ProductVariantResponse::from)
                .toList();
        return CanonicalProductDetailResponse.from(product, variants);
    }

    @Transactional
    public CanonicalProductResponse createProduct(CreateCanonicalProductRequest request) {
        String trimmedName = request.name().trim();
        if (canonicalProductRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new ConflictException("Já existe um produto canônico cadastrado com este nome.");
        }

        CanonicalProduct product = new CanonicalProduct(
                trimmedName,
                request.category().trim(),
                request.baseUnit()
        );
        return CanonicalProductResponse.from(canonicalProductRepository.save(product));
    }

    @Transactional(readOnly = true)
    public List<ProductVariantResponse> listVariantsByProduct(UUID canonicalProductId) {
        findCanonicalProductOrThrow(canonicalProductId);
        return productVariantRepository
                .findAllByCanonicalProductIdOrderByBrandAscVariantNameAsc(canonicalProductId)
                .stream()
                .map(ProductVariantResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductVariantResponse> searchVariants(
            String query,
            UUID canonicalProductId,
            String ean,
            int limit
    ) {
        String normalizedEan = normalizeAndValidateEan(ean);
        int safeLimit = clampLimit(limit);
        return productVariantRepository.searchFuzzy(
                        normalizeNullable(query),
                        canonicalProductId,
                        normalizedEan,
                        safeLimit
                )
                .stream()
                .map(ProductVariantResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EanLookupResponse lookupByEan(String rawEan) {
        String normalizedEan = normalizeAndValidateEan(rawEan);
        if (normalizedEan == null) {
            throw new IllegalArgumentException("Código EAN deve conter entre 8 e 14 dígitos numéricos.");
        }

        Optional<ProductVariant> existing = productVariantRepository.findWithCanonicalProductByEan(normalizedEan);
        if (existing.isPresent()) {
            ProductVariant variant = existing.get();
            return new EanLookupResponse(
                    normalizedEan,
                    true,
                    ProductVariantResponse.from(variant),
                    variant.getCanonicalProduct().getName(),
                    null
            );
        }

        ExternalProductSuggestionResponse suggestion = externalEanLookupClient
                .lookupByEan(normalizedEan)
                .orElse(null);
        return new EanLookupResponse(normalizedEan, false, null, null, suggestion);
    }

    @Transactional
    public ProductVariantResponse createVariant(UUID canonicalProductId, CreateProductVariantRequest request) {
        CanonicalProduct product = findCanonicalProductOrThrow(canonicalProductId);
        String normalizedEan = normalizeAndValidateEan(request.ean());
        if (normalizedEan != null && productVariantRepository.existsByEan(normalizedEan)) {
            throw new ConflictException("Já existe uma variante cadastrada com este código EAN.");
        }

        String normalizedUnit = unitConversionService.normalizePackageUnit(request.packageUnit());
        BigDecimal baseQuantity = unitConversionService.toBaseQuantity(
                request.packageQuantity(),
                normalizedUnit,
                product.getBaseUnit()
        );

        ProductVariant variant = new ProductVariant(
                product,
                request.brand().trim(),
                request.variantName().trim(),
                request.packageQuantity(),
                normalizedUnit,
                baseQuantity,
                normalizedEan
        );

        return ProductVariantResponse.from(productVariantRepository.save(variant));
    }

    private CanonicalProduct findCanonicalProductOrThrow(UUID id) {
        return canonicalProductRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produto canônico não encontrado."));
    }

    private String normalizeAndValidateEan(String rawEan) {
        if (rawEan == null || rawEan.isBlank()) {
            return null;
        }
        String digits = rawEan.replaceAll("\\D", "");
        if (digits.length() < 8 || digits.length() > 14) {
            throw new IllegalArgumentException("Código EAN deve conter entre 8 e 14 dígitos numéricos.");
        }
        return digits;
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private int clampLimit(int limit) {
        if (limit <= 0) {
            return 20;
        }
        return Math.min(limit, MAX_LIMIT);
    }
}
