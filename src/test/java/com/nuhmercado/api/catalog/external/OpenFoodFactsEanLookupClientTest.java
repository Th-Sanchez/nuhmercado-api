package com.nuhmercado.api.catalog.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nuhmercado.api.catalog.dto.ExternalProductSuggestionResponse;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OpenFoodFactsEanLookupClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldParseValidProductWithCommaDecimalAndBrandList() {
        OpenFoodFactsEanLookupClient client = new OpenFoodFactsEanLookupClient(
                true, "https://world.openfoodfacts.org", 3, objectMapper
        );
        String json = """
                {
                  "status": 1,
                  "product": {
                    "product_name_pt": "Refrigerante Guaraná Antarctica",
                    "product_name": "Guarana",
                    "brands": "Antarctica, Ambev",
                    "quantity": "1,5 L",
                    "categories_tags": ["pt:bebidas-gaseificadas"]
                  }
                }
                """;

        Optional<ExternalProductSuggestionResponse> result = client.parseResponseBody(json);

        assertThat(result).isPresent();
        assertThat(result.get().source()).isEqualTo("OPEN_FOOD_FACTS");
        assertThat(result.get().productName()).isEqualTo("Refrigerante Guaraná Antarctica");
        assertThat(result.get().brand()).isEqualTo("Antarctica");
        assertThat(result.get().packageQuantity()).isEqualByComparingTo("1.5");
        assertThat(result.get().packageUnit()).isEqualTo("L");
        assertThat(result.get().category()).isEqualTo("Bebidas gaseificadas");
    }

    @Test
    void shouldParseGramsAndMilliliters() {
        OpenFoodFactsEanLookupClient client = new OpenFoodFactsEanLookupClient(
                true, "https://world.openfoodfacts.org", 3, objectMapper
        );
        String gramsJson = """
                { "status": 1, "product": { "product_name": "Café Torrado", "brands": "Pilão", "quantity": "500 g" } }
                """;
        String mlJson = """
                { "status": 1, "product": { "product_name": "Suco", "brands": "Del Valle", "quantity": "200ml" } }
                """;

        assertThat(client.parseResponseBody(gramsJson)).get()
                .satisfies(s -> {
                    assertThat(s.packageQuantity()).isEqualByComparingTo("500");
                    assertThat(s.packageUnit()).isEqualTo("g");
                });
        assertThat(client.parseResponseBody(mlJson)).get()
                .satisfies(s -> {
                    assertThat(s.packageQuantity()).isEqualByComparingTo("200");
                    assertThat(s.packageUnit()).isEqualTo("ml");
                });
    }

    @Test
    void shouldReturnEmptyWhenStatusZeroOrInvalidJsonOrDisabled() {
        OpenFoodFactsEanLookupClient client = new OpenFoodFactsEanLookupClient(
                true, "https://world.openfoodfacts.org", 3, objectMapper
        );
        OpenFoodFactsEanLookupClient disabledClient = new OpenFoodFactsEanLookupClient(
                false, "https://world.openfoodfacts.org", 3, objectMapper
        );

        assertThat(client.parseResponseBody("{\"status\": 0}")).isEmpty();
        assertThat(client.parseResponseBody("{invalid-json")).isEmpty();
        assertThat(disabledClient.lookupByEan("7896005800010")).isEmpty();
    }
}
