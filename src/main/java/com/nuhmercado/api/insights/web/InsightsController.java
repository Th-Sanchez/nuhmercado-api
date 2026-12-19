package com.nuhmercado.api.insights.web;

import com.nuhmercado.api.insights.dto.ReplenishmentSuggestionResponse;
import com.nuhmercado.api.insights.service.ReplenishmentService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/insights")
@Tag(name = "Insights", description = "Sugestões inteligentes de reposição baseadas no histórico pessoal")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class InsightsController {

    private final ReplenishmentService replenishmentService;

    public InsightsController(ReplenishmentService replenishmentService) {
        this.replenishmentService = replenishmentService;
    }

    @GetMapping("/replenishment")
    @Operation(summary = "Sugere produtos próximos de acabar com base na cadência de compras do usuário")
    public ResponseEntity<List<ReplenishmentSuggestionResponse>> getReplenishmentSuggestions(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(replenishmentService.getSuggestions(authenticatedUser.id(), limit));
    }
}
