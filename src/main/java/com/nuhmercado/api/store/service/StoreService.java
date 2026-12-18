package com.nuhmercado.api.store.service;

import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.store.dto.UpdateStoreRequest;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreService {

    private final StoreRepository storeRepository;

    public StoreService(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    @Transactional(readOnly = true)
    public List<StoreResponse> listStores(String query, String city, boolean activeOnly) {
        String normalizedQuery = normalizeNullableText(query);
        String normalizedCity = normalizeNullableText(city);
        return storeRepository.search(normalizedQuery, normalizedCity, activeOnly)
                .stream()
                .map(StoreResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public StoreResponse getById(UUID id) {
        return StoreResponse.from(findStoreOrThrow(id));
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
