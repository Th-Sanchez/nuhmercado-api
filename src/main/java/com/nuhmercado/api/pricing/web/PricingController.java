package com.nuhmercado.api.pricing.web;

import com.nuhmercado.api.pricing.dto.ExternalFeedImportRequest;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportResponse;
import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.pricing.dto.PriceOfferResponse;
import com.nuhmercado.api.pricing.dto.ProductOffersResponse;
import com.nuhmercado.api.pricing.service.CommunityPricingService;
import com.nuhmercado.api.pricing.service.ExternalPriceFeedService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/pricing")
@Tag(name = "Pricing", description = "Base comunitária anônima de preços vigentes e registro manual rápido")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class PricingController {

    private final CommunityPricingService communityPricingService;
    private final ExternalPriceFeedService externalPriceFeedService;

    public PricingController(
            CommunityPricingService communityPricingService,
            ExternalPriceFeedService externalPriceFeedService
    ) {
        this.communityPricingService = communityPricingService;
        this.externalPriceFeedService = externalPriceFeedService;
    }

    @GetMapping("/products/{canonicalProductId}/offers")
    @Operation(summary = "Lista ofertas vigentes (anônimas) de um produto canônico ordenadas pelo menor preço por unidade")
    public ResponseEntity<ProductOffersResponse> getProductOffers(
            @PathVariable UUID canonicalProductId,
            @RequestParam(value = "includeExpired", defaultValue = "false") boolean includeExpired
    ) {
        return ResponseEntity.ok(communityPricingService.getProductOffers(canonicalProductId, includeExpired));
    }

    @PostMapping("/observations/manual")
    @Operation(summary = "Registra manualmente um preço observado na prateleira ou encarte")
    public ResponseEntity<PriceOfferResponse> recordManualPrice(
            @Valid @RequestBody ManualPriceObservationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(communityPricingService.recordManualPrice(request));
    }

    @PostMapping("/feeds/import")
    @Operation(summary = "Importa em lote preços estruturados de um feed externo (source = EXTERNAL_API)")
    public ResponseEntity<ExternalFeedImportResponse> importExternalFeed(
            @Valid @RequestBody ExternalFeedImportRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(externalPriceFeedService.importJsonFeed(request));
    }
}
