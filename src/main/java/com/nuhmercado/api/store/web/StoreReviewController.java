package com.nuhmercado.api.store.web;

import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import com.nuhmercado.api.store.dto.StoreReviewItemResponse;
import com.nuhmercado.api.store.dto.StoreReviewsOverviewResponse;
import com.nuhmercado.api.store.dto.UpsertStoreReviewRequest;
import com.nuhmercado.api.store.service.StoreReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}/reviews")
@Tag(name = "Store Reviews", description = "Avaliações comunitárias de limpeza, infraestrutura, qualidade e atendimento")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class StoreReviewController {

    private final StoreReviewService storeReviewService;

    public StoreReviewController(StoreReviewService storeReviewService) {
        this.storeReviewService = storeReviewService;
    }

    @GetMapping
    @Operation(summary = "Retorna resumo das médias e avaliações recentes de um mercado")
    public ResponseEntity<StoreReviewsOverviewResponse> getStoreReviews(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID storeId
    ) {
        return ResponseEntity.ok(storeReviewService.getStoreReviews(authenticatedUser.id(), storeId));
    }

    @PutMapping("/me")
    @Operation(summary = "Cria ou atualiza a avaliação do usuário autenticado para o mercado")
    public ResponseEntity<StoreReviewItemResponse> upsertMyReview(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID storeId,
            @Valid @RequestBody UpsertStoreReviewRequest request
    ) {
        return ResponseEntity.ok(storeReviewService.upsertMyReview(authenticatedUser.id(), storeId, request));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Remove a avaliação do usuário autenticado para o mercado")
    public ResponseEntity<Void> deleteMyReview(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID storeId
    ) {
        storeReviewService.deleteMyReview(authenticatedUser.id(), storeId);
        return ResponseEntity.noContent().build();
    }
}
