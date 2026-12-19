package com.nuhmercado.api.shoppinglist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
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
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListItemResponse;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListItemRepository;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ShoppingListServiceTest {

    @Mock
    private ShoppingListRepository shoppingListRepository;

    @Mock
    private ShoppingListItemRepository shoppingListItemRepository;

    @Mock
    private CanonicalProductRepository canonicalProductRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    private ShoppingListService service;
    private UUID userId;
    private UUID listId;
    private UUID productId;
    private ShoppingList list;
    private CanonicalProduct product;

    @BeforeEach
    void setUp() {
        service = new ShoppingListService(
                shoppingListRepository,
                shoppingListItemRepository,
                canonicalProductRepository,
                productVariantRepository,
                new UnitConversionService()
        );
        userId = UUID.randomUUID();
        listId = UUID.randomUUID();
        productId = UUID.randomUUID();
        list = new ShoppingList(userId, "Compras da Semana");
        ReflectionTestUtils.setField(list, "id", listId);
        product = new CanonicalProduct("Arroz Branco Tipo 1", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(product, "id", productId);
    }

    @Test
    void shouldAddCheapestItemClearingBrandsAndVariant() {
        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));
        when(shoppingListRepository.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(shoppingListItemRepository.save(any(ShoppingListItem.class))).thenAnswer(inv -> {
            ShoppingListItem saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        ShoppingListItemResponse response = service.addItem(userId, listId, new AddShoppingListItemRequest(
                productId, new BigDecimal("5"), "kg", PreferenceMode.CHEAPEST, List.of("Camil"), UUID.randomUUID()
        ));

        assertThat(response.preferenceMode()).isEqualTo(PreferenceMode.CHEAPEST);
        assertThat(response.preferredBrands()).isEmpty();
        assertThat(response.preferredVariantId()).isNull();
    }

    @Test
    void shouldRejectSpecificBrandsWhenEmpty() {
        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.addItem(userId, listId, new AddShoppingListItemRequest(
                productId, new BigDecimal("5"), "kg", PreferenceMode.SPECIFIC_BRANDS, List.of("  "), null
        ))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldDeduplicateSpecificBrands() {
        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));
        when(shoppingListRepository.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(shoppingListItemRepository.save(any(ShoppingListItem.class))).thenAnswer(inv -> {
            ShoppingListItem saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        ShoppingListItemResponse response = service.addItem(userId, listId, new AddShoppingListItemRequest(
                productId, new BigDecimal("5"), "kg", PreferenceMode.SPECIFIC_BRANDS,
                List.of(" Camil ", "camil", "Tio João"), null
        ));

        assertThat(response.preferredBrands()).containsExactly("Camil", "Tio João");
    }

    @Test
    void shouldRejectVariantFromDifferentCanonicalProduct() {
        CanonicalProduct otherProduct = new CanonicalProduct("Feijão Carioca", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(otherProduct, "id", UUID.randomUUID());
        ProductVariant wrongVariant = new ProductVariant(
                otherProduct, "Camil", "Feijão Camil 1kg", new BigDecimal("1"), "kg", new BigDecimal("1.0000"), null
        );
        UUID variantId = UUID.randomUUID();
        ReflectionTestUtils.setField(wrongVariant, "id", variantId);

        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(canonicalProductRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productVariantRepository.findById(variantId)).thenReturn(Optional.of(wrongVariant));

        assertThatThrownBy(() -> service.addItem(userId, listId, new AddShoppingListItemRequest(
                productId, new BigDecimal("5"), "kg", PreferenceMode.SPECIFIC_VARIANT, null, variantId
        ))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldSetAndClearBoughtAtWhenTogglingStatus() {
        UUID itemId = UUID.randomUUID();
        ShoppingListItem item = new ShoppingListItem(
                list, product, new BigDecimal("5"), "kg", PreferenceMode.CHEAPEST, List.of(), null
        );
        ReflectionTestUtils.setField(item, "id", itemId);

        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByIdAndShoppingListId(itemId, listId)).thenReturn(Optional.of(item));
        when(shoppingListRepository.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(shoppingListItemRepository.save(any(ShoppingListItem.class))).thenAnswer(inv -> inv.getArgument(0));

        ShoppingListItemResponse bought = service.updateItem(userId, listId, itemId, new UpdateShoppingListItemRequest(
                null, null, null, null, null, ShoppingListItemStatus.BOUGHT
        ));
        assertThat(bought.status()).isEqualTo(ShoppingListItemStatus.BOUGHT);
        assertThat(bought.boughtAt()).isNotNull();

        ShoppingListItemResponse pending = service.updateItem(userId, listId, itemId, new UpdateShoppingListItemRequest(
                null, null, null, null, null, ShoppingListItemStatus.PENDING
        ));
        assertThat(pending.status()).isEqualTo(ShoppingListItemStatus.PENDING);
        assertThat(pending.boughtAt()).isNull();
    }

    @Test
    void shouldIsolateListsByUser() {
        UUID otherUserId = UUID.randomUUID();
        when(shoppingListRepository.findByIdAndUserId(listId, otherUserId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetail(otherUserId, listId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
