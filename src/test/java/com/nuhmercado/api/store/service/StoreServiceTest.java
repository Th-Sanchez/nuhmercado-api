package com.nuhmercado.api.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.shared.geo.HaversineDistanceProvider;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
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
class StoreServiceTest {

    @Mock
    private StoreRepository storeRepository;

    private StoreService storeService;

    @BeforeEach
    void setUp() {
        storeService = new StoreService(storeRepository, new HaversineDistanceProvider());
    }

    @Test
    void shouldNormalizeCnpjAndStateWhenCreatingStore() {
        when(storeRepository.existsByCnpj("12345678000195")).thenReturn(false);
        when(storeRepository.save(any(Store.class))).thenAnswer(invocation -> {
            Store saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        StoreResponse response = storeService.create(new CreateStoreRequest(
                "  Mercado Teste  ",
                "  Rede Teste ",
                "12.345.678/0001-95",
                "  Rua Exemplo, 100 ",
                "  São Caetano do Sul ",
                "sp",
                new BigDecimal("-23.620000"),
                new BigDecimal("-46.570000")
        ));

        ArgumentCaptor<Store> captor = ArgumentCaptor.forClass(Store.class);
        verify(storeRepository).save(captor.capture());
        Store persisted = captor.getValue();

        assertThat(persisted.getName()).isEqualTo("Mercado Teste");
        assertThat(persisted.getChainName()).isEqualTo("Rede Teste");
        assertThat(persisted.getCnpj()).isEqualTo("12345678000195");
        assertThat(persisted.getState()).isEqualTo("SP");
        assertThat(response.cnpj()).isEqualTo("12345678000195");
    }

    @Test
    void shouldRejectInvalidCnpj() {
        assertThatThrownBy(() -> storeService.create(new CreateStoreRequest(
                "Mercado Teste",
                null,
                "12345",
                "Rua Exemplo, 100",
                "São Caetano do Sul",
                "SP",
                null,
                null
        ))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectDuplicateCnpj() {
        when(storeRepository.existsByCnpj("12345678000195")).thenReturn(true);

        assertThatThrownBy(() -> storeService.create(new CreateStoreRequest(
                "Mercado Duplicado",
                null,
                "12.345.678/0001-95",
                "Rua Exemplo, 100",
                "São Caetano do Sul",
                "SP",
                null,
                null
        ))).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldThrowNotFoundWhenStoreDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(storeRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> storeService.getById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldSortStoresByProximityAndFilterByRadius() {
        Store near = new Store("Perto", null, null, "Rua A, 1", "São Caetano do Sul", "SP",
                new BigDecimal("-23.623000"), new BigDecimal("-46.554000"));
        Store mid = new Store("Médio", null, null, "Rua B, 2", "São Caetano do Sul", "SP",
                new BigDecimal("-23.619500"), new BigDecimal("-46.544100"));
        Store far = new Store("Longe", null, null, "Rua C, 3", "São Paulo", "SP",
                new BigDecimal("-23.550500"), new BigDecimal("-46.633300"));
        Store noCoords = new Store("Sem Coordenadas", null, null, "Rua D, 4", "São Caetano do Sul", "SP",
                null, null);

        when(storeRepository.search(null, null, true)).thenReturn(List.of(far, mid, noCoords, near));

        List<StoreResponse> result = storeService.listStores(
                null, null, true,
                new BigDecimal("-23.622900"), new BigDecimal("-46.554800"), new BigDecimal("3.00")
        );

        assertThat(result).extracting(StoreResponse::name).containsExactly("Perto", "Médio");
        assertThat(result.get(0).distanceKm()).isLessThan(result.get(1).distanceKm());
    }

    @Test
    void shouldRejectPartialCoordinatesWhenListingStores() {
        assertThatThrownBy(() -> storeService.listStores(
                null, null, true, new BigDecimal("-23.622900"), null, null
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
