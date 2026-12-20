package com.nuhmercado.api.pricing.web;

import com.nuhmercado.api.pricing.dto.OptimizeListResponse;
import com.nuhmercado.api.pricing.service.SingleStoreOptimizerService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/shopping-lists")
@Tag(name = "Pricing", description = "Motor de otimização de cesta e preços comunitários")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ShoppingListOptimizationController {

    private final SingleStoreOptimizerService singleStoreOptimizerService;

    public ShoppingListOptimizationController(SingleStoreOptimizerService singleStoreOptimizerService) {
        this.singleStoreOptimizerService = singleStoreOptimizerService;
    }

    @GetMapping("/{listId}/optimize")
    @Operation(summary = "Calcula o ranking de melhor mercado único e o comparativo de divisão em até 2 mercados considerando custo efetivo, rota, cobertura e nota mínima")
    public ResponseEntity<OptimizeListResponse> optimize(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId,
            @RequestParam(required = false) BigDecimal lat,
            @RequestParam(required = false) BigDecimal lng,
            @RequestParam(required = false) BigDecimal maxRadiusKm,
            @RequestParam(required = false) BigDecimal costPerKm,
            @RequestParam(required = false) BigDecimal timePenaltyPerMin,
            @RequestParam(required = false) BigDecimal minSplitSavings,
            @RequestParam(required = false) BigDecimal secondStopPenalty,
            @RequestParam(required = false) BigDecimal minRating
    ) {
        return ResponseEntity.ok(singleStoreOptimizerService.optimizeSingleStore(
                authenticatedUser.id(),
                listId,
                lat,
                lng,
                maxRadiusKm,
                costPerKm,
                timePenaltyPerMin,
                minSplitSavings,
                secondStopPenalty,
                minRating
        ));
    }
}
