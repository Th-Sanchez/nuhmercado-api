package com.nuhmercado.api.receipt.web;

import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.MonthlySpendingSummaryResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceHistoryDetailResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceVariationResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.ReceiptHistoryPageResponse;
import com.nuhmercado.api.receipt.dto.UndoListCheckRequest;
import com.nuhmercado.api.receipt.dto.UndoListCheckResponse;
import com.nuhmercado.api.receipt.service.ReceiptConfirmationService;
import com.nuhmercado.api.receipt.service.ReceiptHistoryService;
import com.nuhmercado.api.receipt.service.ReceiptScanService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/receipts")
@Tag(name = "Receipts", description = "Leitura híbrida de notinhas fiscais (QR Code + IA Vision), confirmação e baixa automática")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ReceiptController {

    private final ReceiptScanService receiptScanService;
    private final ReceiptConfirmationService receiptConfirmationService;
    private final ReceiptHistoryService receiptHistoryService;

    public ReceiptController(
            ReceiptScanService receiptScanService,
            ReceiptConfirmationService receiptConfirmationService,
            ReceiptHistoryService receiptHistoryService
    ) {
        this.receiptScanService = receiptScanService;
        this.receiptConfirmationService = receiptConfirmationService;
        this.receiptHistoryService = receiptHistoryService;
    }

    @GetMapping
    @Operation(summary = "Lista notinhas confirmadas do usuário autenticado (com paginação e filtro por mês/mercado)")
    public ResponseEntity<ReceiptHistoryPageResponse> listHistory(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "storeId", required = false) UUID storeId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(receiptHistoryService.listConfirmedReceipts(
                authenticatedUser.id(), year, month, storeId, page, size
        ));
    }

    @GetMapping("/summary/monthly")
    @Operation(summary = "Resumo mensal de gastos e distribuição por mercado do usuário autenticado")
    public ResponseEntity<MonthlySpendingSummaryResponse> getMonthlySummary(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month
    ) {
        return ResponseEntity.ok(receiptHistoryService.getMonthlySummary(
                authenticatedUser.id(), year, month
        ));
    }

    @GetMapping("/price-variations")
    @Operation(summary = "Lista variação de preço normalizado dos produtos comprados pelo usuário autenticado")
    public ResponseEntity<List<ProductPriceVariationResponse>> getPriceVariations(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(value = "limit", defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(receiptHistoryService.getPriceVariations(
                authenticatedUser.id(), limit
        ));
    }

    @GetMapping("/price-variations/{canonicalProductId}")
    @Operation(summary = "Histórico cronológico de preços de um produto canônico para o usuário autenticado")
    public ResponseEntity<ProductPriceHistoryDetailResponse> getProductPriceHistory(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID canonicalProductId
    ) {
        return ResponseEntity.ok(receiptHistoryService.getProductPriceHistory(
                authenticatedUser.id(), canonicalProductId
        ));
    }

    @PostMapping(value = "/scan", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Processa foto da notinha fiscal (com metadados opcionais do QR Code)")
    public ResponseEntity<ReceiptDetailResponse> scan(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam("image") MultipartFile image,
            @RequestParam(value = "qrCodeRaw", required = false) String qrCodeRaw,
            @RequestParam(value = "accessKey", required = false) String accessKey,
            @RequestParam(value = "storeId", required = false) UUID storeId
    ) {
        ReceiptDetailResponse response = receiptScanService.scanReceipt(
                authenticatedUser.id(), image, qrCodeRaw, accessKey, storeId
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{receiptId}")
    @Operation(summary = "Consulta detalhes e itens de uma notinha fiscal do usuário autenticado")
    public ResponseEntity<ReceiptDetailResponse> getById(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID receiptId
    ) {
        return ResponseEntity.ok(receiptScanService.getReceipt(authenticatedUser.id(), receiptId));
    }

    @PostMapping("/{receiptId}/confirm")
    @Operation(summary = "Confirma notinha revisada, grava preços, aprende aliases e dá baixa automática na lista")
    public ResponseEntity<ConfirmReceiptResponse> confirm(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID receiptId,
            @Valid @RequestBody ConfirmReceiptRequest request
    ) {
        return ResponseEntity.ok(receiptConfirmationService.confirm(authenticatedUser.id(), receiptId, request));
    }

    @PostMapping("/{receiptId}/undo-list-check")
    @Operation(summary = "Desfaz a baixa automática de itens específicos na lista de compras")
    public ResponseEntity<UndoListCheckResponse> undoListCheck(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID receiptId,
            @Valid @RequestBody UndoListCheckRequest request
    ) {
        return ResponseEntity.ok(receiptConfirmationService.undoAutoCheck(authenticatedUser.id(), receiptId, request));
    }
}
