package com.nuhmercado.api.receipt.web;

import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.UndoListCheckRequest;
import com.nuhmercado.api.receipt.dto.UndoListCheckResponse;
import com.nuhmercado.api.receipt.service.ReceiptConfirmationService;
import com.nuhmercado.api.receipt.service.ReceiptScanService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

    public ReceiptController(
            ReceiptScanService receiptScanService,
            ReceiptConfirmationService receiptConfirmationService
    ) {
        this.receiptScanService = receiptScanService;
        this.receiptConfirmationService = receiptConfirmationService;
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
