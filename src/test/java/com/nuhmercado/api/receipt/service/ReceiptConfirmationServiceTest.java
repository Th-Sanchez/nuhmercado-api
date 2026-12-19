package com.nuhmercado.api.receipt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.pricing.adapter.ReceiptScanAdapter;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.service.PriceObservationService;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptSourceType;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.UndoListCheckRequest;
import com.nuhmercado.api.receipt.dto.UndoListCheckResponse;
import com.nuhmercado.api.receipt.repository.ReceiptRepository;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import com.nuhmercado.api.shared.error.ConflictException;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReceiptConfirmationServiceTest {

    @Mock
    private ReceiptRepository receiptRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private ProductVariantRepository productVariantRepository;
    @Mock
    private StoreItemAliasRepository storeItemAliasRepository;
    @Mock
    private PriceObservationService priceObservationService;
    @Mock
    private ShoppingListRepository shoppingListRepository;
    @Mock
    private ShoppingListItemRepository shoppingListItemRepository;

    private ReceiptConfirmationService service;
    private UUID userId;
    private UUID receiptId;
    private UUID storeId;
    private Receipt receipt;
    private Store store;

    @BeforeEach
    void setUp() {
        service = new ReceiptConfirmationService(
                receiptRepository,
                storeRepository,
                productVariantRepository,
                storeItemAliasRepository,
                new ReceiptScanAdapter(),
                priceObservationService,
                shoppingListRepository,
                shoppingListItemRepository
        );
        userId = UUID.randomUUID();
        receiptId = UUID.randomUUID();
        storeId = UUID.randomUUID();
        store = new Store("Coop", "Coop", null, "Av. Goiás", "São Caetano do Sul", "SP", null, null);
        ReflectionTestUtils.setField(store, "id", storeId);

        receipt = new Receipt(userId, store, null, ReceiptSourceType.QR_AND_PHOTO);
        ReflectionTestUtils.setField(receipt, "id", receiptId);
        receipt.setStatus(ReceiptStatus.PENDING_REVIEW);
    }

    @Test
    void shouldConfirmLearnAliasesRecordPricesAndAutoCheckAllMatchingModes() {
        CanonicalProduct coffee = canonical("Café");
        ProductVariant pilao = variant(coffee, "Pilão", "Café Pilão 500g");

        CanonicalProduct rice = canonical("Arroz");
        ProductVariant tioJoao = variant(rice, "Tio João", "Arroz Tio João 5kg");

        CanonicalProduct milk = canonical("Leite");
        ProductVariant italac = variant(milk, "Italac", "Leite Italac 1L");

        CanonicalProduct oil = canonical("Óleo");
        ProductVariant soya = variant(oil, "Soya", "Óleo Soya 900ml");

        ShoppingList list = new ShoppingList(userId, "Ativa");
        UUID listId = UUID.randomUUID();
        ReflectionTestUtils.setField(list, "id", listId);

        ShoppingListItem itemExact = listItem(list, coffee, PreferenceMode.SPECIFIC_VARIANT, List.of(), pilao);
        ShoppingListItem itemBrand = listItem(list, rice, PreferenceMode.SPECIFIC_BRANDS, List.of("Camil", "Tio João"), null);
        ShoppingListItem itemCheapest = listItem(list, milk, PreferenceMode.CHEAPEST, List.of(), null);
        ShoppingListItem itemDiffBrand = listItem(list, oil, PreferenceMode.SPECIFIC_BRANDS, List.of("Liza"), null);

        when(receiptRepository.findByIdAndUserId(receiptId, userId)).thenReturn(Optional.of(receipt));
        when(storeRepository.findById(storeId)).thenReturn(Optional.of(store));
        when(productVariantRepository.findById(pilao.getId())).thenReturn(Optional.of(pilao));
        when(productVariantRepository.findById(tioJoao.getId())).thenReturn(Optional.of(tioJoao));
        when(productVariantRepository.findById(italac.getId())).thenReturn(Optional.of(italac));
        when(productVariantRepository.findById(soya.getId())).thenReturn(Optional.of(soya));
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(inv -> inv.getArgument(0));
        when(storeItemAliasRepository.findByStoreIdAndRawCode(any(), any())).thenReturn(Optional.empty());
        when(priceObservationService.recordAll(anyList())).thenReturn(List.of(
                new PriceObservation(store, pilao, receiptId, new BigDecimal("25.00"), new BigDecimal("50.0000"), false, PriceSource.RECEIPT_SCAN, Instant.now())
        ));
        when(shoppingListRepository.findAllByUserIdAndStatusOrderByUpdatedAtDesc(userId, ShoppingListStatus.ACTIVE))
                .thenReturn(List.of(list));
        when(shoppingListItemRepository.findAllByShoppingListIdOrderByStatusAscCreatedAtAsc(listId))
                .thenReturn(List.of(itemExact, itemBrand, itemCheapest, itemDiffBrand));

        ConfirmReceiptRequest request = new ConfirmReceiptRequest(
                storeId,
                Instant.now(),
                new BigDecimal("70.00"),
                null,
                true,
                List.of(
                        new ConfirmReceiptItemRequest("001", "CAFE PILAO", BigDecimal.ONE, "UN", new BigDecimal("25.00"), BigDecimal.ZERO, new BigDecimal("25.00"), pilao.getId()),
                        new ConfirmReceiptItemRequest("002", "ARR TIO JOAO", BigDecimal.ONE, "UN", new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"), tioJoao.getId()),
                        new ConfirmReceiptItemRequest("003", "LEITE ITALAC", BigDecimal.ONE, "UN", new BigDecimal("6.00"), BigDecimal.ZERO, new BigDecimal("6.00"), italac.getId()),
                        new ConfirmReceiptItemRequest("004", "OLEO SOYA", BigDecimal.ONE, "UN", new BigDecimal("9.00"), BigDecimal.ZERO, new BigDecimal("9.00"), soya.getId())
                )
        );

        ConfirmReceiptResponse response = service.confirm(userId, receiptId, request);

        assertThat(response.receipt().status()).isEqualTo(ReceiptStatus.CONFIRMED);
        assertThat(response.aliasesLearned()).isEqualTo(4);
        assertThat(response.checkedShoppingListId()).isEqualTo(listId);
        assertThat(response.autoCheckedItems()).hasSize(4);
        assertThat(response.autoCheckedItems()).anyMatch(i -> i.matchType().equals("EXACT_VARIANT") && !i.differentBrandWarning());
        assertThat(response.autoCheckedItems()).anyMatch(i -> i.matchType().equals("BRAND_MATCH") && !i.differentBrandWarning());
        assertThat(response.autoCheckedItems()).anyMatch(i -> i.matchType().equals("CANONICAL_MATCH") && !i.differentBrandWarning());
        assertThat(response.autoCheckedItems()).anyMatch(i -> i.matchType().equals("CANONICAL_DIFFERENT_BRAND") && i.differentBrandWarning());

        ArgumentCaptor<StoreItemAlias> aliasCaptor = ArgumentCaptor.forClass(StoreItemAlias.class);
        verify(storeItemAliasRepository, org.mockito.Mockito.times(4)).save(aliasCaptor.capture());
        assertThat(aliasCaptor.getAllValues()).allMatch(StoreItemAlias::isVerifiedByUser);
    }

    @Test
    void shouldRejectAlreadyConfirmedReceipt() {
        receipt.setStatus(ReceiptStatus.CONFIRMED);
        when(receiptRepository.findByIdAndUserId(receiptId, userId)).thenReturn(Optional.of(receipt));

        assertThatThrownBy(() -> service.confirm(userId, receiptId, new ConfirmReceiptRequest(
                storeId, Instant.now(), new BigDecimal("10.00"), null, true,
                List.of(new ConfirmReceiptItemRequest("001", "ITEM", BigDecimal.ONE, "UN", new BigDecimal("10.00"), BigDecimal.ZERO, new BigDecimal("10.00"), null))
        ))).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldUndoAutoCheckedItems() {
        ShoppingList list = new ShoppingList(userId, "Ativa");
        UUID listId = UUID.randomUUID();
        ReflectionTestUtils.setField(list, "id", listId);

        CanonicalProduct coffee = canonical("Café");
        ShoppingListItem boughtItem = listItem(list, coffee, PreferenceMode.CHEAPEST, List.of(), null);
        boughtItem.setStatus(ShoppingListItemStatus.BOUGHT);
        boughtItem.setBoughtAt(Instant.now());

        when(receiptRepository.findByIdAndUserId(receiptId, userId)).thenReturn(Optional.of(receipt));
        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByIdAndShoppingListId(boughtItem.getId(), listId))
                .thenReturn(Optional.of(boughtItem));

        UndoListCheckResponse response = service.undoAutoCheck(
                userId, receiptId, new UndoListCheckRequest(listId, List.of(boughtItem.getId()))
        );

        assertThat(response.revertedCount()).isEqualTo(1);
        assertThat(boughtItem.getStatus()).isEqualTo(ShoppingListItemStatus.PENDING);
        assertThat(boughtItem.getBoughtAt()).isNull();
    }

    private CanonicalProduct canonical(String name) {
        CanonicalProduct product = new CanonicalProduct(name, "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        return product;
    }

    private ProductVariant variant(CanonicalProduct canonical, String brand, String name) {
        ProductVariant variant = new ProductVariant(
                canonical, brand, name, new BigDecimal("1"), "kg", new BigDecimal("1.0000"), null
        );
        ReflectionTestUtils.setField(variant, "id", UUID.randomUUID());
        return variant;
    }

    private ShoppingListItem listItem(
            ShoppingList list,
            CanonicalProduct product,
            PreferenceMode mode,
            List<String> brands,
            ProductVariant variant
    ) {
        ShoppingListItem item = new ShoppingListItem(
                list, product, BigDecimal.ONE, "kg", mode, brands, variant
        );
        ReflectionTestUtils.setField(item, "id", UUID.randomUUID());
        return item;
    }
}
