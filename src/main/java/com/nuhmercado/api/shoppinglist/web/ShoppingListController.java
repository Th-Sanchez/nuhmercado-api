package com.nuhmercado.api.shoppinglist.web;

import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListDetailResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListItemResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.service.ShoppingListService;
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
@RequestMapping("/api/v1/shopping-lists")
@Tag(name = "Shopping Lists", description = "Gestão de listas de compras e modos de preferência (genérico vs. marca)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ShoppingListController {

    private final ShoppingListService shoppingListService;

    public ShoppingListController(ShoppingListService shoppingListService) {
        this.shoppingListService = shoppingListService;
    }

    @GetMapping
    @Operation(summary = "Lista as listas de compras do usuário autenticado")
    public ResponseEntity<List<ShoppingListSummaryResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) ShoppingListStatus status
    ) {
        return ResponseEntity.ok(shoppingListService.listByUser(authenticatedUser.id(), status));
    }

    @PostMapping
    @Operation(summary = "Cria uma nova lista de compras")
    public ResponseEntity<ShoppingListSummaryResponse> create(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Valid @RequestBody CreateShoppingListRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shoppingListService.create(authenticatedUser.id(), request));
    }

    @GetMapping("/{listId}")
    @Operation(summary = "Retorna os detalhes e itens de uma lista de compras")
    public ResponseEntity<ShoppingListDetailResponse> getDetail(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId
    ) {
        return ResponseEntity.ok(shoppingListService.getDetail(authenticatedUser.id(), listId));
    }

    @PatchMapping("/{listId}")
    @Operation(summary = "Atualiza nome ou status de uma lista de compras")
    public ResponseEntity<ShoppingListSummaryResponse> update(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId,
            @Valid @RequestBody UpdateShoppingListRequest request
    ) {
        return ResponseEntity.ok(shoppingListService.update(authenticatedUser.id(), listId, request));
    }

    @DeleteMapping("/{listId}")
    @Operation(summary = "Exclui uma lista de compras e seus itens")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId
    ) {
        shoppingListService.delete(authenticatedUser.id(), listId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{listId}/items")
    @Operation(summary = "Adiciona um item à lista com preferência (mais barato ou marca/variante específica)")
    public ResponseEntity<ShoppingListItemResponse> addItem(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId,
            @Valid @RequestBody AddShoppingListItemRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shoppingListService.addItem(authenticatedUser.id(), listId, request));
    }

    @PatchMapping("/{listId}/items/{itemId}")
    @Operation(summary = "Atualiza quantidade, preferência ou status (PENDING/BOUGHT) de um item")
    public ResponseEntity<ShoppingListItemResponse> updateItem(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId,
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateShoppingListItemRequest request
    ) {
        return ResponseEntity.ok(shoppingListService.updateItem(authenticatedUser.id(), listId, itemId, request));
    }

    @DeleteMapping("/{listId}/items/{itemId}")
    @Operation(summary = "Remove um item da lista")
    public ResponseEntity<Void> deleteItem(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID listId,
            @PathVariable UUID itemId
    ) {
        shoppingListService.deleteItem(authenticatedUser.id(), listId, itemId);
        return ResponseEntity.noContent().build();
    }
}
