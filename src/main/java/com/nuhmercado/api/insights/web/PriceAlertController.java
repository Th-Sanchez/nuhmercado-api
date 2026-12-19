package com.nuhmercado.api.insights.web;

import com.nuhmercado.api.insights.dto.CreatePriceAlertRequest;
import com.nuhmercado.api.insights.dto.PriceAlertResponse;
import com.nuhmercado.api.insights.dto.UpdatePriceAlertRequest;
import com.nuhmercado.api.insights.service.PriceAlertService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/price-alerts")
@Tag(name = "Price Alerts", description = "Alertas pessoais de preço-alvo comparados com ofertas comunitárias")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class PriceAlertController {

    private final PriceAlertService priceAlertService;

    public PriceAlertController(PriceAlertService priceAlertService) {
        this.priceAlertService = priceAlertService;
    }

    @GetMapping
    @Operation(summary = "Lista alertas de preço-alvo do usuário avaliados contra ofertas vigentes")
    public ResponseEntity<List<PriceAlertResponse>> listAlerts(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(defaultValue = "false") boolean onlyTriggered
    ) {
        return ResponseEntity.ok(priceAlertService.listAlerts(authenticatedUser.id(), onlyTriggered));
    }

    @PostMapping
    @Operation(summary = "Cria um novo alerta de preço-alvo")
    public ResponseEntity<PriceAlertResponse> createAlert(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Valid @RequestBody CreatePriceAlertRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(priceAlertService.createAlert(authenticatedUser.id(), request));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Atualiza o preço-alvo ou status ativo de um alerta")
    public ResponseEntity<PriceAlertResponse> updateAlert(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID id,
            @Valid @RequestBody UpdatePriceAlertRequest request
    ) {
        return ResponseEntity.ok(priceAlertService.updateAlert(authenticatedUser.id(), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove um alerta de preço-alvo")
    public ResponseEntity<Void> deleteAlert(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID id
    ) {
        priceAlertService.deleteAlert(authenticatedUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
