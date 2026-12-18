package com.nuhmercado.api.shared.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Verificação de disponibilidade da API")
public class HealthController {

    @GetMapping
    @Operation(summary = "Verifica se a API está disponível")
    public ResponseEntity<HealthResponse> check() {
        return ResponseEntity.ok(new HealthResponse("UP", "nuhmercado-api", Instant.now()));
    }

    public record HealthResponse(String status, String service, Instant timestamp) {
    }
}
