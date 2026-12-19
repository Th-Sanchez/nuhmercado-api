package com.nuhmercado.api.receipt.service;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.pricing.adapter.ReceiptScanAdapter;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.service.PriceObservationService;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptItem;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.dto.AutoCheckedItemResponse;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.ReceiptItemResponse;
import com.nuhmercado.api.receipt.dto.UndoListCheckRequest;
import com.nuhmercado.api.receipt.dto.UndoListCheckResponse;
import com.nuhmercado.api.receipt.repository.ReceiptRepository;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListItemRepository;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListRepository;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptConfirmationService {

    private final ReceiptRepository receiptRepository;
    private final StoreRepository storeRepository;
    private final ProductVariantRepository productVariantRepository;
    private final StoreItemAliasRepository storeItemAliasRepository;
    private final ReceiptScanAdapter receiptScanAdapter;
    private final PriceObservationService priceObservationService;
    private final ShoppingListRepository shoppingListRepository;
    private final ShoppingListItemRepository shoppingListItemRepository;

    public ReceiptConfirmationService(
            ReceiptRepository receiptRepository,
            StoreRepository storeRepository,
            ProductVariantRepository productVariantRepository,
            StoreItemAliasRepository storeItemAliasRepository,
            ReceiptScanAdapter receiptScanAdapter,
            PriceObservationService priceObservationService,
            ShoppingListRepository shoppingListRepository,
            ShoppingListItemRepository shoppingListItemRepository
    ) {
        this.receiptRepository = receiptRepository;
        this.storeRepository = storeRepository;
        this.productVariantRepository = productVariantRepository;
        this.storeItemAliasRepository = storeItemAliasRepository;
        this.receiptScanAdapter = receiptScanAdapter;
        this.priceObservationService = priceObservationService;
        this.shoppingListRepository = shoppingListRepository;
        this.shoppingListItemRepository = shoppingListItemRepository;
    }

    @Transactional
    public ConfirmReceiptResponse confirm(UUID userId, UUID receiptId, ConfirmReceiptRequest request) {
        Receipt receipt = receiptRepository.findByIdAndUserId(receiptId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notinha fiscal não encontrada."));

        if (receipt.getStatus() == ReceiptStatus.CONFIRMED) {
            throw new ConflictException("Esta notinha já foi confirmada anteriormente.");
        }
        if (receipt.getStatus() == ReceiptStatus.FAILED) {
            throw new IllegalArgumentException("Não é possível confirmar uma notinha que falhou na leitura.");
        }

        Store store = storeRepository.findById(request.storeId())
                .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));

        Instant purchasedAt = request.purchasedAt() != null
                ? request.purchasedAt()
                : (receipt.getPurchasedAt() != null ? receipt.getPurchasedAt() : Instant.now());

        receipt.setStore(store);
        receipt.setPurchasedAt(purchasedAt);
        receipt.getItems().clear();

        BigDecimal computedTotal = BigDecimal.ZERO;
        List<ProductVariant> mappedVariants = new ArrayList<>();
        int lineNumber = 1;
        for (ConfirmReceiptItemRequest itemReq : request.items()) {
            ProductVariant variant = null;
            if (itemReq.productVariantId() != null) {
                variant = productVariantRepository.findById(itemReq.productVariantId())
                        .orElseThrow(() -> new ResourceNotFoundException("Variante do produto não encontrada."));
                mappedVariants.add(variant);
            }

            BigDecimal discount = itemReq.discount() != null ? itemReq.discount() : BigDecimal.ZERO;
            ReceiptItem item = new ReceiptItem(
                    lineNumber++,
                    normalizeNullable(itemReq.rawCode()),
                    itemReq.rawDescription().trim(),
                    itemReq.quantity(),
                    normalizeNullable(itemReq.unit()),
                    itemReq.unitPrice(),
                    discount,
                    itemReq.totalPrice(),
                    variant
            );
            receipt.addItem(item);
            computedTotal = computedTotal.add(itemReq.totalPrice());
        }

        receipt.setTotalAmount(request.totalAmount() != null ? request.totalAmount() : computedTotal);
        receipt.setStatus(ReceiptStatus.CONFIRMED);

        Receipt savedReceipt = receiptRepository.save(receipt);

        int aliasesLearned = upsertVerifiedAliases(store, savedReceipt.getItems());

        List<NormalizedPriceInput> priceInputs = receiptScanAdapter.extractObservations(savedReceipt);
        List<PriceObservation> recordedPrices = priceObservationService.recordAll(priceInputs);

        UUID checkedListId = null;
        List<AutoCheckedItemResponse> autoChecked = List.of();
        if (request.shouldAutoCheckList() && !mappedVariants.isEmpty()) {
            Optional<ShoppingList> targetList = resolveTargetShoppingList(userId, request.shoppingListId());
            if (targetList.isPresent()) {
                ShoppingList list = targetList.get();
                checkedListId = list.getId();
                autoChecked = autoCheckShoppingListItems(list, mappedVariants, purchasedAt);
            }
        }

        List<ReceiptItemResponse> itemResponses = savedReceipt.getItems().stream()
                .map(item -> ReceiptItemResponse.from(item, item.getProductVariant() != null))
                .toList();

        return new ConfirmReceiptResponse(
                ReceiptDetailResponse.from(savedReceipt, itemResponses),
                recordedPrices.size(),
                aliasesLearned,
                checkedListId,
                autoChecked
        );
    }

    @Transactional
    public UndoListCheckResponse undoAutoCheck(UUID userId, UUID receiptId, UndoListCheckRequest request) {
        receiptRepository.findByIdAndUserId(receiptId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notinha fiscal não encontrada."));

        ShoppingList list = shoppingListRepository.findByIdAndUserId(request.shoppingListId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Lista de compras não encontrada."));

        List<UUID> revertedIds = new ArrayList<>();
        for (UUID itemId : request.itemIds()) {
            Optional<ShoppingListItem> optItem = shoppingListItemRepository
                    .findByIdAndShoppingListId(itemId, list.getId());
            if (optItem.isPresent()) {
                ShoppingListItem item = optItem.get();
                if (item.getStatus() == ShoppingListItemStatus.BOUGHT) {
                    item.setStatus(ShoppingListItemStatus.PENDING);
                    item.setBoughtAt(null);
                    shoppingListItemRepository.save(item);
                    revertedIds.add(item.getId());
                }
            }
        }

        if (!revertedIds.isEmpty()) {
            list.touch();
            shoppingListRepository.save(list);
        }

        return new UndoListCheckResponse(revertedIds.size(), revertedIds);
    }

    private int upsertVerifiedAliases(Store store, List<ReceiptItem> items) {
        int count = 0;
        for (ReceiptItem item : items) {
            if (item.getProductVariant() == null) {
                continue;
            }

            String rawCode = normalizeNullable(item.getRawCode());
            Optional<StoreItemAlias> existing = rawCode != null
                    ? storeItemAliasRepository.findByStoreIdAndRawCode(store.getId(), rawCode)
                    : storeItemAliasRepository.findByStoreIdAndRawDescriptionIgnoreCase(
                            store.getId(), item.getRawDescription().trim()
                    );

            if (existing.isPresent()) {
                StoreItemAlias alias = existing.get();
                alias.setProductVariant(item.getProductVariant());
                alias.setRawDescription(item.getRawDescription().trim());
                alias.setConfidence(new BigDecimal("1.0000"));
                alias.setVerifiedByUser(true);
                storeItemAliasRepository.save(alias);
            } else {
                StoreItemAlias alias = new StoreItemAlias(
                        store,
                        rawCode,
                        item.getRawDescription().trim(),
                        item.getProductVariant(),
                        new BigDecimal("1.0000"),
                        true
                );
                storeItemAliasRepository.save(alias);
            }
            count++;
        }
        return count;
    }

    private Optional<ShoppingList> resolveTargetShoppingList(UUID userId, UUID explicitListId) {
        if (explicitListId != null) {
            return shoppingListRepository.findByIdAndUserId(explicitListId, userId);
        }
        List<ShoppingList> activeLists = shoppingListRepository
                .findAllByUserIdAndStatusOrderByUpdatedAtDesc(userId, ShoppingListStatus.ACTIVE);
        return activeLists.isEmpty() ? Optional.empty() : Optional.of(activeLists.get(0));
    }

    private List<AutoCheckedItemResponse> autoCheckShoppingListItems(
            ShoppingList list,
            List<ProductVariant> purchasedVariants,
            Instant purchasedAt
    ) {
        List<ShoppingListItem> items = shoppingListItemRepository
                .findAllByShoppingListIdOrderByStatusAscCreatedAtAsc(list.getId());

        List<AutoCheckedItemResponse> checked = new ArrayList<>();
        Set<UUID> matchedListItemIds = new HashSet<>();

        for (ShoppingListItem listItem : items) {
            if (listItem.getStatus() != ShoppingListItemStatus.PENDING
                    || matchedListItemIds.contains(listItem.getId())) {
                continue;
            }

            MatchCandidate candidate = findBestMatch(listItem, purchasedVariants);
            if (candidate != null) {
                listItem.setStatus(ShoppingListItemStatus.BOUGHT);
                listItem.setBoughtAt(purchasedAt);
                shoppingListItemRepository.save(listItem);
                matchedListItemIds.add(listItem.getId());

                checked.add(new AutoCheckedItemResponse(
                        listItem.getId(),
                        listItem.getCanonicalProduct().getName(),
                        candidate.variant().getVariantName(),
                        candidate.matchType(),
                        candidate.differentBrandWarning()
                ));
            }
        }

        if (!checked.isEmpty()) {
            list.touch();
            shoppingListRepository.save(list);
        }

        return checked;
    }

    private MatchCandidate findBestMatch(ShoppingListItem listItem, List<ProductVariant> purchasedVariants) {
        UUID targetCanonicalId = listItem.getCanonicalProduct().getId();
        PreferenceMode mode = listItem.getPreferenceMode();

        if (mode == PreferenceMode.SPECIFIC_VARIANT && listItem.getPreferredVariant() != null) {
            UUID targetVariantId = listItem.getPreferredVariant().getId();
            for (ProductVariant variant : purchasedVariants) {
                if (variant.getId().equals(targetVariantId)) {
                    return new MatchCandidate(variant, "EXACT_VARIANT", false);
                }
            }
        }

        if (mode == PreferenceMode.SPECIFIC_BRANDS) {
            for (ProductVariant variant : purchasedVariants) {
                if (variant.getCanonicalProduct().getId().equals(targetCanonicalId)
                        && matchesAnyBrand(variant.getBrand(), listItem.getPreferredBrands())) {
                    return new MatchCandidate(variant, "BRAND_MATCH", false);
                }
            }
        }

        for (ProductVariant variant : purchasedVariants) {
            if (variant.getCanonicalProduct().getId().equals(targetCanonicalId)) {
                if (mode == PreferenceMode.CHEAPEST) {
                    return new MatchCandidate(variant, "CANONICAL_MATCH", false);
                }
                return new MatchCandidate(variant, "CANONICAL_DIFFERENT_BRAND", true);
            }
        }

        return null;
    }

    private boolean matchesAnyBrand(String purchasedBrand, List<String> preferredBrands) {
        if (purchasedBrand == null || preferredBrands == null) {
            return false;
        }
        return preferredBrands.stream().anyMatch(b -> b != null && b.equalsIgnoreCase(purchasedBrand.trim()));
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private record MatchCandidate(
            ProductVariant variant,
            String matchType,
            boolean differentBrandWarning
    ) {
    }
}
