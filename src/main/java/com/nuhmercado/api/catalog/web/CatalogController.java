package com.nuhmercado.api.catalog.web;

import com.nuhmercado.api.catalog.dto.CanonicalProductDetailResponse;
import com.nuhmercado.api.catalog.dto.CanonicalProductResponse;
import com.nuhmercado.api.catalog.dto.CreateCanonicalProductRequest;
import com.nuhmercado.api.catalog.dto.CreateCatalogVariantRequest;
import com.nuhmercado.api.catalog.dto.CreateProductVariantRequest;
import com.nuhmercado.api.catalog.dto.EanLookupResponse;
import com.nuhmercado.api.catalog.dto.ProductVariantResponse;
import com.nuhmercado.api.catalog.service.CatalogService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Catalog", description = "Catálogo em 2 níveis (produtos genéricos e variantes) com busca fuzzy")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/products")
    @Operation(summary = "Busca fuzzy de produtos canônicos (autocomplete)")
    public ResponseEntity<List<CanonicalProductResponse>> searchProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(catalogService.searchProducts(q, category, limit));
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "Retorna detalhes do produto canônico com variantes e marcas disponíveis")
    public ResponseEntity<CanonicalProductDetailResponse> getProductDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(catalogService.getProductDetail(id));
    }

    @PostMapping("/products")
    @Operation(summary = "Cria um novo produto canônico")
    public ResponseEntity<CanonicalProductResponse> createProduct(
            @Valid @RequestBody CreateCanonicalProductRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createProduct(request));
    }

    @GetMapping("/products/{id}/variants")
    @Operation(summary = "Lista todas as variantes de um produto canônico")
    public ResponseEntity<List<ProductVariantResponse>> listVariantsByProduct(@PathVariable UUID id) {
        return ResponseEntity.ok(catalogService.listVariantsByProduct(id));
    }

    @PostMapping("/products/{id}/variants")
    @Operation(summary = "Cria uma variante para o produto canônico com conversão automática para unidade base")
    public ResponseEntity<ProductVariantResponse> createVariant(
            @PathVariable UUID id,
            @Valid @RequestBody CreateProductVariantRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createVariant(id, request));
    }

    @GetMapping("/variants")
    @Operation(summary = "Busca fuzzy de variantes por marca, nome, produto canônico ou EAN")
    public ResponseEntity<List<ProductVariantResponse>> searchVariants(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID canonicalProductId,
            @RequestParam(required = false) String ean,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(catalogService.searchVariants(q, canonicalProductId, ean, limit));
    }

    @GetMapping("/variants/by-ean/{ean}")
    @Operation(summary = "Consulta variante por código EAN com fallback opcional para Open Food Facts")
    public ResponseEntity<EanLookupResponse> lookupVariantByEan(@PathVariable String ean) {
        return ResponseEntity.ok(catalogService.lookupByEan(ean));
    }

    @PostMapping("/variants")
    @Operation(summary = "Cadastra uma nova variante vinculada a um produto canônico (inclui código EAN)")
    public ResponseEntity<ProductVariantResponse> createVariantDirect(
            @Valid @RequestBody CreateCatalogVariantRequest request
    ) {
        CreateProductVariantRequest mapped = new CreateProductVariantRequest(
                request.brand(),
                request.variantName(),
                request.packageQuantity(),
                request.packageUnit(),
                request.ean()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createVariant(request.canonicalProductId(), mapped));
    }
}
