package com.nuhmercado.api.store.web;

import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.store.dto.UpdateStoreRequest;
import com.nuhmercado.api.store.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores")
@Tag(name = "Stores", description = "Consulta e cadastro de mercados físicos")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class StoreController {

    private final StoreService storeService;

    public StoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    @GetMapping
    @Operation(summary = "Lista ou busca mercados por nome, rede, cidade ou proximidade (lat/lng/radiusKm)")
    public ResponseEntity<List<StoreResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(required = false) BigDecimal lat,
            @RequestParam(required = false) BigDecimal lng,
            @RequestParam(required = false) BigDecimal radiusKm
    ) {
        return ResponseEntity.ok(storeService.listStores(q, city, activeOnly, lat, lng, radiusKm));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Retorna os detalhes de um mercado pelo ID")
    public ResponseEntity<StoreResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(storeService.getById(id));
    }

    @PostMapping
    @Operation(summary = "Cadastra um novo mercado")
    public ResponseEntity<StoreResponse> create(@Valid @RequestBody CreateStoreRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(storeService.create(request));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Atualiza dados de um mercado existente")
    public ResponseEntity<StoreResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateStoreRequest request
    ) {
        return ResponseEntity.ok(storeService.update(id, request));
    }
}
