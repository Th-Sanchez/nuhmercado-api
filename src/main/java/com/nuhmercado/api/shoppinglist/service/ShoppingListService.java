package com.nuhmercado.api.shoppinglist.service;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.catalog.service.UnitConversionService;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListDetailResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListItemResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListItemRepository;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShoppingListService {

    private final ShoppingListRepository shoppingListRepository;
    private final ShoppingListItemRepository shoppingListItemRepository;
    private final CanonicalProductRepository canonicalProductRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UnitConversionService unitConversionService;

    public ShoppingListService(
            ShoppingListRepository shoppingListRepository,
            ShoppingListItemRepository shoppingListItemRepository,
            CanonicalProductRepository canonicalProductRepository,
            ProductVariantRepository productVariantRepository,
            UnitConversionService unitConversionService
    ) {
        this.shoppingListRepository = shoppingListRepository;
        this.shoppingListItemRepository = shoppingListItemRepository;
        this.canonicalProductRepository = canonicalProductRepository;
        this.productVariantRepository = productVariantRepository;
        this.unitConversionService = unitConversionService;
    }

    @Transactional(readOnly = true)
    public List<ShoppingListSummaryResponse> listByUser(UUID userId, ShoppingListStatus status) {
        List<ShoppingList> lists = status == null
                ? shoppingListRepository.findAllByUserIdOrderByUpdatedAtDesc(userId)
                : shoppingListRepository.findAllByUserIdAndStatusOrderByUpdatedAtDesc(userId, status);

        return lists.stream()
                .map(list -> ShoppingListSummaryResponse.from(
                        list,
                        shoppingListItemRepository.countByShoppingListIdAndStatus(list.getId(), ShoppingListItemStatus.PENDING),
                        shoppingListItemRepository.countByShoppingListIdAndStatus(list.getId(), ShoppingListItemStatus.BOUGHT)
                ))
                .toList();
    }

    @Transactional
    public ShoppingListSummaryResponse create(UUID userId, CreateShoppingListRequest request) {
        ShoppingList list = new ShoppingList(userId, request.name().trim());
        ShoppingList saved = shoppingListRepository.save(list);
        return ShoppingListSummaryResponse.from(saved, 0, 0);
    }

    @Transactional(readOnly = true)
    public ShoppingListDetailResponse getDetail(UUID userId, UUID listId) {
        ShoppingList list = findOwnedListOrThrow(userId, listId);
        List<ShoppingListItemResponse> items = shoppingListItemRepository
                .findAllByShoppingListIdOrderByStatusAscCreatedAtAsc(list.getId())
                .stream()
                .map(ShoppingListItemResponse::from)
                .toList();
        return ShoppingListDetailResponse.from(list, items);
    }

    @Transactional
    public ShoppingListSummaryResponse update(UUID userId, UUID listId, UpdateShoppingListRequest request) {
        ShoppingList list = findOwnedListOrThrow(userId, listId);

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.length() < 2) {
                throw new IllegalArgumentException("Nome da lista deve ter pelo menos 2 caracteres.");
            }
            list.setName(trimmedName);
        }
        if (request.status() != null) {
            list.setStatus(request.status());
        }

        ShoppingList saved = shoppingListRepository.save(list);
        return ShoppingListSummaryResponse.from(
                saved,
                shoppingListItemRepository.countByShoppingListIdAndStatus(saved.getId(), ShoppingListItemStatus.PENDING),
                shoppingListItemRepository.countByShoppingListIdAndStatus(saved.getId(), ShoppingListItemStatus.BOUGHT)
        );
    }

    @Transactional
    public void delete(UUID userId, UUID listId) {
        ShoppingList list = findOwnedListOrThrow(userId, listId);
        shoppingListRepository.delete(list);
    }

    @Transactional
    public ShoppingListItemResponse addItem(UUID userId, UUID listId, AddShoppingListItemRequest request) {
        ShoppingList list = findOwnedListOrThrow(userId, listId);
        CanonicalProduct product = canonicalProductRepository.findById(request.canonicalProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Produto canônico não encontrado."));

        String normalizedUnit = unitConversionService.normalizePackageUnit(request.desiredUnit());
        unitConversionService.toBaseQuantity(request.desiredQuantity(), normalizedUnit, product.getBaseUnit());

        ResolvedPreference resolved = resolvePreference(
                product,
                request.preferenceMode(),
                request.preferredBrands(),
                request.preferredVariantId()
        );

        ShoppingListItem item = new ShoppingListItem(
                list,
                product,
                request.desiredQuantity(),
                normalizedUnit,
                resolved.mode(),
                resolved.brands(),
                resolved.variant()
        );

        list.touch();
        shoppingListRepository.save(list);
        return ShoppingListItemResponse.from(shoppingListItemRepository.save(item));
    }

    @Transactional
    public ShoppingListItemResponse updateItem(
            UUID userId,
            UUID listId,
            UUID itemId,
            UpdateShoppingListItemRequest request
    ) {
        ShoppingList list = findOwnedListOrThrow(userId, listId);
        ShoppingListItem item = shoppingListItemRepository.findByIdAndShoppingListId(itemId, list.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Item da lista não encontrado."));

        if (request.desiredQuantity() != null) {
            item.setDesiredQuantity(request.desiredQuantity());
        }
        if (request.desiredUnit() != null) {
            String normalizedUnit = unitConversionService.normalizePackageUnit(request.desiredUnit());
            item.setDesiredUnit(normalizedUnit);
        }
        if (request.desiredQuantity() != null || request.desiredUnit() != null) {
            unitConversionService.toBaseQuantity(
                    item.getDesiredQuantity(),
                    item.getDesiredUnit(),
                    item.getCanonicalProduct().getBaseUnit()
            );
        }

        if (request.preferenceMode() != null || request.preferredBrands() != null || request.preferredVariantId() != null) {
            PreferenceMode targetMode = request.preferenceMode() != null ? request.preferenceMode() : item.getPreferenceMode();
            List<String> targetBrands = request.preferredBrands() != null ? request.preferredBrands() : item.getPreferredBrands();
            UUID targetVariantId = request.preferredVariantId() != null
                    ? request.preferredVariantId()
                    : (item.getPreferredVariant() != null ? item.getPreferredVariant().getId() : null);

            ResolvedPreference resolved = resolvePreference(
                    item.getCanonicalProduct(),
                    targetMode,
                    targetBrands,
                    targetVariantId
            );
            item.setPreferenceMode(resolved.mode());
            item.setPreferredBrands(resolved.brands());
            item.setPreferredVariant(resolved.variant());
        }

        if (request.status() != null) {
            item.setStatus(request.status());
            if (request.status() == ShoppingListItemStatus.BOUGHT) {
                item.setBoughtAt(Instant.now());
            } else {
                item.setBoughtAt(null);
            }
        }

        list.touch();
        shoppingListRepository.save(list);
        return ShoppingListItemResponse.from(shoppingListItemRepository.save(item));
    }

    @Transactional
    public void deleteItem(UUID userId, UUID listId, UUID itemId) {
        ShoppingList list = findOwnedListOrThrow(userId, listId);
        ShoppingListItem item = shoppingListItemRepository.findByIdAndShoppingListId(itemId, list.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Item da lista não encontrado."));
        shoppingListItemRepository.delete(item);
        list.touch();
        shoppingListRepository.save(list);
    }

    private ShoppingList findOwnedListOrThrow(UUID userId, UUID listId) {
        return shoppingListRepository.findByIdAndUserId(listId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Lista de compras não encontrada."));
    }

    private ResolvedPreference resolvePreference(
            CanonicalProduct product,
            PreferenceMode mode,
            List<String> rawBrands,
            UUID variantId
    ) {
        return switch (mode) {
            case CHEAPEST -> new ResolvedPreference(PreferenceMode.CHEAPEST, List.of(), null);
            case SPECIFIC_BRANDS -> {
                List<String> sanitized = sanitizeBrands(rawBrands);
                if (sanitized.isEmpty()) {
                    throw new IllegalArgumentException("Informe pelo menos uma marca para o modo SPECIFIC_BRANDS.");
                }
                yield new ResolvedPreference(PreferenceMode.SPECIFIC_BRANDS, sanitized, null);
            }
            case SPECIFIC_VARIANT -> {
                if (variantId == null) {
                    throw new IllegalArgumentException("Informe a variante desejada para o modo SPECIFIC_VARIANT.");
                }
                ProductVariant variant = productVariantRepository.findById(variantId)
                        .orElseThrow(() -> new ResourceNotFoundException("Variante do produto não encontrada."));
                if (!variant.getCanonicalProduct().getId().equals(product.getId())) {
                    throw new IllegalArgumentException("A variante informada não pertence ao produto canônico selecionado.");
                }
                yield new ResolvedPreference(PreferenceMode.SPECIFIC_VARIANT, List.of(), variant);
            }
        };
    }

    private List<String> sanitizeBrands(List<String> rawBrands) {
        if (rawBrands == null || rawBrands.isEmpty()) {
            return List.of();
        }
        Map<String, String> uniqueByLower = new LinkedHashMap<>();
        for (String brand : rawBrands) {
            if (brand == null || brand.isBlank()) {
                continue;
            }
            String trimmed = brand.trim();
            uniqueByLower.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return List.copyOf(uniqueByLower.values());
    }

    private record ResolvedPreference(
            PreferenceMode mode,
            List<String> brands,
            ProductVariant variant
    ) {
    }
}
