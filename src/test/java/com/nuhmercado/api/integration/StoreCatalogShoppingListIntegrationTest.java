package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.dto.CanonicalProductDetailResponse;
import com.nuhmercado.api.catalog.dto.CanonicalProductResponse;
import com.nuhmercado.api.catalog.dto.CreateProductVariantRequest;
import com.nuhmercado.api.catalog.dto.ProductVariantResponse;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListDetailResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListItemResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.UpdateShoppingListRequest;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;

class StoreCatalogShoppingListIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID BEANS_ID = UUID.fromString("22222222-2222-4222-8222-000000000002");
    private static final UUID COFFEE_ID = UUID.fromString("22222222-2222-4222-8222-000000000003");
    private static final UUID OIL_ID = UUID.fromString("22222222-2222-4222-8222-000000000005");
    private static final UUID PILAO_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000006");
    private static final UUID BEANS_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000004");

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeEach
    void configureRequestFactory() {
        restTemplate.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());
    }

    @Test
    void shouldSeedAndSearchStoresAndRejectDuplicateCnpj() {
        HttpHeaders headers = authHeaders(registerUser("Stores Tester"));

        ResponseEntity<List<StoreResponse>> seeded = restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {}
        );
        assertThat(seeded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(seeded.getBody()).hasSizeGreaterThanOrEqualTo(8);

        ResponseEntity<List<StoreResponse>> found = restTemplate.exchange(
                "/api/v1/stores?q=joanin",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {}
        );
        assertThat(found.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(found.getBody()).isNotEmpty();
        assertThat(found.getBody().get(0).name()).contains("Joanin");

        CreateStoreRequest createReq = new CreateStoreRequest(
                "Mercado IT",
                "Rede IT",
                "11.222.333/0001-81",
                "Rua Teste IT, 10",
                "São Caetano do Sul",
                "sp",
                new BigDecimal("-23.621000"),
                new BigDecimal("-46.571000")
        );
        ResponseEntity<StoreResponse> created = restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.POST,
                new HttpEntity<>(createReq, headers),
                StoreResponse.class
        );
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().cnpj()).isEqualTo("11222333000181");
        assertThat(created.getBody().state()).isEqualTo("SP");

        ResponseEntity<String> duplicate = restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.POST,
                new HttpEntity<>(createReq, headers),
                String.class
        );
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldSupportFuzzyCatalogSearchUnitConversionAndEanUniqueness() {
        HttpHeaders headers = authHeaders(registerUser("Catalog Tester"));

        ResponseEntity<List<CanonicalProductResponse>> typoSearch = restTemplate.exchange(
                "/api/v1/catalog/products?q=aroz",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {}
        );
        assertThat(typoSearch.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(typoSearch.getBody()).isNotEmpty();
        assertThat(typoSearch.getBody().get(0).name()).isEqualTo("Arroz Branco Tipo 1");

        ResponseEntity<List<CanonicalProductResponse>> abbrevSearch = restTemplate.exchange(
                "/api/v1/catalog/products?q=leit int",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {}
        );
        assertThat(abbrevSearch.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(abbrevSearch.getBody()).isNotEmpty();
        assertThat(abbrevSearch.getBody().get(0).name()).isEqualTo("Leite Integral UHT");

        CreateProductVariantRequest coffeeVariant = new CreateProductVariantRequest(
                "Marca IT",
                "Café IT 500g",
                new BigDecimal("500"),
                "g",
                "7891112223334"
        );
        ResponseEntity<ProductVariantResponse> createdCoffee = restTemplate.exchange(
                "/api/v1/catalog/products/" + COFFEE_ID + "/variants",
                HttpMethod.POST,
                new HttpEntity<>(coffeeVariant, headers),
                ProductVariantResponse.class
        );
        assertThat(createdCoffee.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createdCoffee.getBody().baseQuantity()).isEqualByComparingTo("0.5000");
        assertThat(createdCoffee.getBody().baseUnit()).isEqualTo(BaseUnit.KG);

        CreateProductVariantRequest oilVariant = new CreateProductVariantRequest(
                "Marca IT",
                "Óleo IT 250ml",
                new BigDecimal("250"),
                "ml",
                "7891112223335"
        );
        ResponseEntity<ProductVariantResponse> createdOil = restTemplate.exchange(
                "/api/v1/catalog/products/" + OIL_ID + "/variants",
                HttpMethod.POST,
                new HttpEntity<>(oilVariant, headers),
                ProductVariantResponse.class
        );
        assertThat(createdOil.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createdOil.getBody().baseQuantity()).isEqualByComparingTo("0.2500");

        ResponseEntity<String> duplicateEan = restTemplate.exchange(
                "/api/v1/catalog/products/" + COFFEE_ID + "/variants",
                HttpMethod.POST,
                new HttpEntity<>(coffeeVariant, headers),
                String.class
        );
        assertThat(duplicateEan.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        CreateProductVariantRequest incompatibleUnit = new CreateProductVariantRequest(
                "Marca IT",
                "Café Inválido",
                new BigDecimal("500"),
                "ml",
                null
        );
        ResponseEntity<String> badUnit = restTemplate.exchange(
                "/api/v1/catalog/products/" + COFFEE_ID + "/variants",
                HttpMethod.POST,
                new HttpEntity<>(incompatibleUnit, headers),
                String.class
        );
        assertThat(badUnit.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<CanonicalProductDetailResponse> detail = restTemplate.exchange(
                "/api/v1/catalog/products/" + COFFEE_ID,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                CanonicalProductDetailResponse.class
        );
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(detail.getBody().availableBrands()).contains("Pilão", "Melitta", "Marca IT");
    }

    @Test
    void shouldValidatePreferenceModesToggleBoughtAndIsolateUsers() {
        HttpHeaders userA = authHeaders(registerUser("User A"));
        HttpHeaders userB = authHeaders(registerUser("User B"));

        ResponseEntity<ShoppingListSummaryResponse> listResp = restTemplate.exchange(
                "/api/v1/shopping-lists",
                HttpMethod.POST,
                new HttpEntity<>(new CreateShoppingListRequest("Compras da Família"), userA),
                ShoppingListSummaryResponse.class
        );
        assertThat(listResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID listId = listResp.getBody().id();

        ResponseEntity<ShoppingListItemResponse> cheapest = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        RICE_ID, new BigDecimal("5"), "kg", PreferenceMode.CHEAPEST, null, null
                ), userA),
                ShoppingListItemResponse.class
        );
        assertThat(cheapest.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<ShoppingListItemResponse> specificBrands = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        RICE_ID, new BigDecimal("5"), "kg", PreferenceMode.SPECIFIC_BRANDS,
                        List.of("Camil", "Tio João"), null
                ), userA),
                ShoppingListItemResponse.class
        );
        assertThat(specificBrands.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(specificBrands.getBody().preferredBrands()).containsExactly("Camil", "Tio João");

        ResponseEntity<ShoppingListItemResponse> specificVariant = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        COFFEE_ID, new BigDecimal("500"), "g", PreferenceMode.SPECIFIC_VARIANT,
                        null, PILAO_VARIANT_ID
                ), userA),
                ShoppingListItemResponse.class
        );
        assertThat(specificVariant.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(specificVariant.getBody().preferredVariantId()).isEqualTo(PILAO_VARIANT_ID);

        ResponseEntity<String> emptyBrands = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        BEANS_ID, new BigDecimal("1"), "kg", PreferenceMode.SPECIFIC_BRANDS, List.of(), null
                ), userA),
                String.class
        );
        assertThat(emptyBrands.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<String> wrongVariant = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        COFFEE_ID, new BigDecimal("500"), "g", PreferenceMode.SPECIFIC_VARIANT,
                        null, BEANS_VARIANT_ID
                ), userA),
                String.class
        );
        assertThat(wrongVariant.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        UUID itemId = cheapest.getBody().id();
        ResponseEntity<ShoppingListItemResponse> bought = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items/" + itemId,
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateShoppingListItemRequest(
                        null, null, null, null, null, ShoppingListItemStatus.BOUGHT
                ), userA),
                ShoppingListItemResponse.class
        );
        assertThat(bought.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(bought.getBody().status()).isEqualTo(ShoppingListItemStatus.BOUGHT);
        assertThat(bought.getBody().boughtAt()).isNotNull();

        ResponseEntity<ShoppingListDetailResponse> detail = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId,
                HttpMethod.GET,
                new HttpEntity<>(userA),
                ShoppingListDetailResponse.class
        );
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(detail.getBody().items()).hasSize(3);

        // Isolamento estrito: User B não pode acessar, editar, excluir nem adicionar itens na lista de User A.
        assertThat(restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId, HttpMethod.GET, new HttpEntity<>(userB), String.class
        ).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId, HttpMethod.PATCH,
                new HttpEntity<>(new UpdateShoppingListRequest("Invadida", null), userB), String.class
        ).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items", HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        RICE_ID, new BigDecimal("1"), "kg", PreferenceMode.CHEAPEST, null, null
                ), userB), String.class
        ).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId, HttpMethod.DELETE, new HttpEntity<>(userB), String.class
        ).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private String registerUser(String name) {
        String email = "it." + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest(name, email, "SenhaForte123!"),
                AuthResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().accessToken();
    }

    private HttpHeaders authHeaders(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
