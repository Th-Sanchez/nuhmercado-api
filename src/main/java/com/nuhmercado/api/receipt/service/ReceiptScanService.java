package com.nuhmercado.api.receipt.service;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptItem;
import com.nuhmercado.api.receipt.domain.ReceiptSourceType;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.ReceiptItemResponse;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.receipt.repository.ReceiptRepository;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ReceiptExtractionFailedException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReceiptScanService {

    private final ReceiptRepository receiptRepository;
    private final StoreRepository storeRepository;
    private final StoreItemAliasRepository storeItemAliasRepository;
    private final QrCodeMetadataParser qrCodeMetadataParser;
    private final ReceiptVisionExtractor receiptVisionExtractor;
    private final TransactionOperations transactionOperations;

    public ReceiptScanService(
            ReceiptRepository receiptRepository,
            StoreRepository storeRepository,
            StoreItemAliasRepository storeItemAliasRepository,
            QrCodeMetadataParser qrCodeMetadataParser,
            ReceiptVisionExtractor receiptVisionExtractor,
            TransactionOperations transactionOperations
    ) {
        this.receiptRepository = receiptRepository;
        this.storeRepository = storeRepository;
        this.storeItemAliasRepository = storeItemAliasRepository;
        this.qrCodeMetadataParser = qrCodeMetadataParser;
        this.receiptVisionExtractor = receiptVisionExtractor;
        this.transactionOperations = transactionOperations;
    }

    /**
     * Executa o pipeline híbrido fora de uma transação longa para não reter conexões
     * durante chamadas externas ao provedor de IA Vision.
     */
    public ReceiptDetailResponse scanReceipt(
            UUID userId,
            MultipartFile image,
            String qrCodeRaw,
            String explicitAccessKey,
            UUID explicitStoreId
    ) {
        byte[] imageBytes = readAndValidateImage(image);
        String contentType = image.getContentType();

        QrCodeMetadata qrMetadata = qrCodeMetadataParser.parse(qrCodeRaw, explicitAccessKey);
        if (qrMetadata.hasAccessKey() && receiptRepository.existsByAccessKey(qrMetadata.accessKey())) {
            throw new ConflictException("Esta notinha fiscal já foi registrada anteriormente.");
        }

        ReceiptSourceType sourceType = (qrCodeRaw != null && !qrCodeRaw.isBlank())
                ? ReceiptSourceType.QR_AND_PHOTO
                : ReceiptSourceType.PHOTO_ONLY;

        ExtractedReceiptData extracted;
        try {
            extracted = receiptVisionExtractor.extract(imageBytes, contentType, qrMetadata);
        } catch (ReceiptExtractionFailedException ex) {
            saveFailedReceipt(userId, explicitStoreId, qrMetadata, sourceType, ex.getMessage());
            throw ex;
        }

        return transactionOperations.execute(status ->
                savePendingReviewReceipt(userId, explicitStoreId, qrMetadata, sourceType, extracted)
        );
    }

    @Transactional(readOnly = true)
    public ReceiptDetailResponse getReceipt(UUID userId, UUID receiptId) {
        Receipt receipt = receiptRepository.findByIdAndUserId(receiptId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notinha fiscal não encontrada."));
        List<ReceiptItemResponse> items = receipt.getItems().stream()
                .map(item -> ReceiptItemResponse.from(item, item.getProductVariant() != null))
                .toList();
        return ReceiptDetailResponse.from(receipt, items);
    }

    private void saveFailedReceipt(
            UUID userId,
            UUID explicitStoreId,
            QrCodeMetadata qrMetadata,
            ReceiptSourceType sourceType,
            String reason
    ) {
        Store store = explicitStoreId != null ? storeRepository.findById(explicitStoreId).orElse(null) : null;
        Receipt failed = new Receipt(userId, store, qrMetadata.accessKey(), sourceType);
        failed.setStatus(ReceiptStatus.FAILED);
        failed.setPurchasedAt(qrMetadata.purchasedAt());
        failed.setTotalAmount(qrMetadata.totalAmount());
        failed.setFailureReason(reason);
        receiptRepository.save(failed);
    }

    private ReceiptDetailResponse savePendingReviewReceipt(
            UUID userId,
            UUID explicitStoreId,
            QrCodeMetadata qrMetadata,
            ReceiptSourceType sourceType,
            ExtractedReceiptData extracted
    ) {
        Store store = resolveStore(explicitStoreId, qrMetadata.cnpj(), extracted.storeCnpj(), extracted.storeName());

        Receipt receipt = new Receipt(userId, store, qrMetadata.accessKey(), sourceType);
        receipt.setPurchasedAt(extracted.purchasedAt() != null ? extracted.purchasedAt() : qrMetadata.purchasedAt());
        receipt.setTotalAmount(extracted.totalAmount() != null ? extracted.totalAmount() : qrMetadata.totalAmount());
        receipt.setRawPayloadJson(extracted.rawPayload());
        receipt.setStatus(ReceiptStatus.PENDING_REVIEW);

        List<ReceiptItemResponse> itemResponses = new ArrayList<>();
        int lineNumber = 1;
        for (ExtractedReceiptItem extractedItem : extracted.items()) {
            Optional<ProductVariant> aliasVariant = store != null
                    ? resolveAlias(store.getId(), extractedItem.rawCode(), extractedItem.rawDescription())
                    : Optional.empty();

            ReceiptItem item = new ReceiptItem(
                    lineNumber++,
                    normalizeNullable(extractedItem.rawCode()),
                    extractedItem.rawDescription().trim(),
                    extractedItem.quantity(),
                    normalizeNullable(extractedItem.unit()),
                    extractedItem.unitPrice() != null ? extractedItem.unitPrice() : extractedItem.totalPrice(),
                    extractedItem.discount() != null ? extractedItem.discount() : BigDecimal.ZERO,
                    extractedItem.totalPrice(),
                    aliasVariant.orElse(null)
            );
            receipt.addItem(item);
        }

        Receipt saved = receiptRepository.save(receipt);
        for (ReceiptItem savedItem : saved.getItems()) {
            itemResponses.add(ReceiptItemResponse.from(savedItem, savedItem.getProductVariant() != null));
        }

        return ReceiptDetailResponse.from(saved, itemResponses);
    }

    private Store resolveStore(UUID explicitStoreId, String qrCnpj, String visionCnpj, String visionStoreName) {
        if (explicitStoreId != null) {
            return storeRepository.findById(explicitStoreId).orElse(null);
        }
        if (qrCnpj != null) {
            Optional<Store> byQrCnpj = storeRepository.findByCnpj(qrCnpj);
            if (byQrCnpj.isPresent()) {
                return byQrCnpj.get();
            }
        }
        if (visionCnpj != null) {
            Optional<Store> byVisionCnpj = storeRepository.findByCnpj(visionCnpj);
            if (byVisionCnpj.isPresent()) {
                return byVisionCnpj.get();
            }
        }
        if (visionStoreName != null && !visionStoreName.isBlank()) {
            List<Store> candidates = storeRepository.search(visionStoreName.trim(), null, true);
            if (!candidates.isEmpty()) {
                return candidates.get(0);
            }
        }
        return null;
    }

    private Optional<ProductVariant> resolveAlias(UUID storeId, String rawCode, String rawDescription) {
        String code = normalizeNullable(rawCode);
        if (code != null) {
            Optional<StoreItemAlias> byCode = storeItemAliasRepository.findByStoreIdAndRawCode(storeId, code);
            if (byCode.isPresent()) {
                return Optional.of(byCode.get().getProductVariant());
            }
        }
        if (rawDescription != null && !rawDescription.isBlank()) {
            return storeItemAliasRepository
                    .findByStoreIdAndRawDescriptionIgnoreCase(storeId, rawDescription.trim())
                    .map(StoreItemAlias::getProductVariant);
        }
        return Optional.empty();
    }

    private byte[] readAndValidateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new IllegalArgumentException("A foto da notinha é obrigatória.");
        }
        String contentType = image.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new IllegalArgumentException("Envie um arquivo de imagem válido (JPEG, PNG ou WEBP).");
        }
        try {
            return image.getBytes();
        } catch (Exception ex) {
            throw new IllegalArgumentException("Não foi possível ler o arquivo de imagem enviado.");
        }
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
