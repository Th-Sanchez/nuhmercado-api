package com.nuhmercado.api.store.service;

import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.shared.geo.HaversineDistanceProvider;
import com.nuhmercado.api.shared.geo.RouteDistanceProvider;
import com.nuhmercado.api.shared.geo.RouteEstimate;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreRatingSummaryResponse;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.store.dto.UpdateStoreRequest;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreService {

    private final StoreRepository storeRepository;
    private final RouteDistanceProvider routeDistanceProvider;
    private final StoreReviewService storeReviewService;

    @Autowired
    public StoreService(
            StoreRepository storeRepository,
            RouteDistanceProvider routeDistanceProvider,
            StoreReviewService storeReviewService
    ) {
        this.storeRepository = storeRepository;
        this.routeDistanceProvider = routeDistanceProvider;
        this.storeReviewService = storeReviewService;
    }

    public StoreService(StoreRepository storeRepository, RouteDistanceProvider routeDistanceProvider) {
        this(storeRepository, routeDistanceProvider, null);
    }

    @Transactional(readOnly = true)
    public List<StoreResponse> listStores(String query, String city, boolean activeOnly) {
        return listStores(query, city, activeOnly, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<StoreResponse> listStores(
            String query,
            String city,
            boolean activeOnly,
            BigDecimal lat,
            BigDecimal lng,
            BigDecimal radiusKm
    ) {
        if ((lat == null) != (lng == null)) {
            throw new IllegalArgumentException("Informe latitude e longitude juntas para buscar por proximidade.");
        }
        if (radiusKm != null && radiusKm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Raio de busca deve ser maior que zero.");
        }

        String normalizedQuery = normalizeNullableText(query);
        String normalizedCity = normalizeNullableText(city);
        List<Store> stores = storeRepository.search(normalizedQuery, normalizedCity, activeOnly);
        List<UUID> storeIds = stores.stream()
                .map(Store::getId)
                .filter(Objects::nonNull)
                .toList();
        Map<UUID, StoreRatingSummaryResponse> ratingMap = storeReviewService != null && !storeIds.isEmpty()
                ? storeReviewService.getRatingSummariesByStoreIds(storeIds)
                : Map.of();

        if (lat == null) {
            return stores.stream()
                    .map(store -> {
                        StoreRatingSummaryResponse rating = store.getId() != null ? ratingMap.get(store.getId()) : null;
                        return StoreResponse.from(
                                store,
                                null,
                                null,
                                rating != null ? rating.averageRating() : null,
                                rating != null ? rating.ratingsCount() : 0L
                        );
                    })
                    .toList();
        }

        HaversineDistanceProvider.validateCoordinates(lat, lng, "origem");
        return stores.stream()
                .filter(store -> store.getLatitude() != null && store.getLongitude() != null)
                .map(store -> {
                    RouteEstimate estimate = routeDistanceProvider.estimate(
                            lat, lng, store.getLatitude(), store.getLongitude()
                    );
                    StoreRatingSummaryResponse rating = store.getId() != null ? ratingMap.get(store.getId()) : null;
                    return StoreResponse.from(
                            store,
                            estimate.oneWayKm(),
                            estimate.oneWayMinutes(),
                            rating != null ? rating.averageRating() : null,
                            rating != null ? rating.ratingsCount() : 0L
                    );
                })
                .filter(resp -> radiusKm == null || resp.distanceKm().compareTo(radiusKm) <= 0)
                .sorted(Comparator.comparing(StoreResponse::distanceKm)
                        .thenComparing(StoreResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public StoreResponse getById(UUID id) {
        Store store = findStoreOrThrow(id);
        StoreRatingSummaryResponse rating = storeReviewService != null
                ? storeReviewService.getRatingSummariesByStoreIds(List.of(store.getId())).get(store.getId())
                : null;
        return StoreResponse.from(
                store,
                null,
                null,
                rating != null ? rating.averageRating() : null,
                rating != null ? rating.ratingsCount() : 0L
        );
    }

    @Transactional
    public StoreResponse create(CreateStoreRequest request) {
        String normalizedCnpj = normalizeAndValidateCnpj(request.cnpj());
        if (normalizedCnpj != null && storeRepository.existsByCnpj(normalizedCnpj)) {
            throw new ConflictException("Já existe um mercado cadastrado com este CNPJ.");
        }

        String normalizedState = normalizeAndValidateState(request.state());
        Store store = new Store(
                request.name().trim(),
                normalizeNullableText(request.chainName()),
                normalizedCnpj,
                request.address().trim(),
                request.city().trim(),
                normalizedState,
                request.latitude(),
                request.longitude()
        );

        return StoreResponse.from(storeRepository.save(store));
    }

    @Transactional
    public StoreResponse update(UUID id, UpdateStoreRequest request) {
        Store store = findStoreOrThrow(id);

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.length() < 2) {
                throw new IllegalArgumentException("Nome do mercado deve ter pelo menos 2 caracteres.");
            }
            store.setName(trimmedName);
        }
        if (request.chainName() != null) {
            store.setChainName(normalizeNullableText(request.chainName()));
        }
        if (request.cnpj() != null) {
            String normalizedCnpj = normalizeAndValidateCnpj(request.cnpj());
            if (normalizedCnpj != null && !normalizedCnpj.equals(store.getCnpj())
                    && storeRepository.existsByCnpj(normalizedCnpj)) {
                throw new ConflictException("Já existe um mercado cadastrado com este CNPJ.");
            }
            store.setCnpj(normalizedCnpj);
        }
        if (request.address() != null) {
            String trimmedAddress = request.address().trim();
            if (trimmedAddress.isEmpty()) {
                throw new IllegalArgumentException("Endereço não pode ser vazio.");
            }
            store.setAddress(trimmedAddress);
        }
        if (request.city() != null) {
            String trimmedCity = request.city().trim();
            if (trimmedCity.isEmpty()) {
                throw new IllegalArgumentException("Cidade não pode ser vazia.");
            }
            store.setCity(trimmedCity);
        }
        if (request.state() != null) {
            store.setState(normalizeAndValidateState(request.state()));
        }
        if (request.latitude() != null) {
            store.setLatitude(request.latitude());
        }
        if (request.longitude() != null) {
            store.setLongitude(request.longitude());
        }
        if (request.active() != null) {
            store.setActive(request.active());
        }

        return StoreResponse.from(storeRepository.save(store));
    }

    private Store findStoreOrThrow(UUID id) {
        return storeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));
    }

    private String normalizeAndValidateCnpj(String rawCnpj) {
        if (rawCnpj == null || rawCnpj.isBlank()) {
            return null;
        }
        String digits = rawCnpj.replaceAll("\\D", "");
        if (digits.length() != 14) {
            throw new IllegalArgumentException("CNPJ deve conter exatamente 14 dígitos numéricos.");
        }
        return digits;
    }

    private String normalizeAndValidateState(String rawState) {
        if (rawState == null || rawState.isBlank()) {
            throw new IllegalArgumentException("UF é obrigatória.");
        }
        String normalized = rawState.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("^[A-Z]{2}$")) {
            throw new IllegalArgumentException("UF deve conter exatamente 2 letras.");
        }
        return normalized;
    }

    private String normalizeNullableText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
