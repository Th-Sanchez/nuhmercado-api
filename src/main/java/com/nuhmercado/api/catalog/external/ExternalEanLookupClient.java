package com.nuhmercado.api.catalog.external;

import com.nuhmercado.api.catalog.dto.ExternalProductSuggestionResponse;
import java.util.Optional;

public interface ExternalEanLookupClient {

    Optional<ExternalProductSuggestionResponse> lookupByEan(String ean);
}
