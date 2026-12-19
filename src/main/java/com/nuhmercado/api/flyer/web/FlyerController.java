package com.nuhmercado.api.flyer.web;

import com.nuhmercado.api.flyer.dto.ConfirmFlyerRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerResponse;
import com.nuhmercado.api.flyer.dto.FlyerDetailResponse;
import com.nuhmercado.api.flyer.service.FlyerImportService;
import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/flyers")
@Tag(name = "Flyers", description = "Importação e revisão em lote de encartes/folhetos de ofertas")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class FlyerController {

    private final FlyerImportService flyerImportService;

    public FlyerController(FlyerImportService flyerImportService) {
        this.flyerImportService = flyerImportService;
    }

    @PostMapping(value = "/scan", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Extrai ofertas de uma foto de encarte de supermercado (Vision/Stub)")
    public ResponseEntity<FlyerDetailResponse> scan(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestPart("image") MultipartFile image,
            @RequestParam("storeId") UUID storeId,
            @RequestParam(value = "validUntil", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validUntil
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(flyerImportService.scanFlyer(authenticatedUser.id(), image, storeId, validUntil));
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Confirma e publica em lote as promoções revisadas de um encarte na base comunitária")
    public ResponseEntity<ConfirmFlyerResponse> confirm(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable UUID id,
            @Valid @RequestBody ConfirmFlyerRequest request
    ) {
        return ResponseEntity.ok(flyerImportService.confirmFlyer(authenticatedUser.id(), id, request));
    }
}
