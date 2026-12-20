package com.nuhmercado.api.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.domain.StoreReview;
import com.nuhmercado.api.store.dto.StoreReviewItemResponse;
import com.nuhmercado.api.store.dto.UpsertStoreReviewRequest;
import com.nuhmercado.api.store.repository.StoreRepository;
import com.nuhmercado.api.store.repository.StoreReviewRepository;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class StoreReviewServiceTest {

    @Mock
    private StoreReviewRepository storeReviewRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private UserRepository userRepository;

    private StoreReviewService service;
    private UUID userId;
    private UUID storeId;
    private User user;
    private Store store;

    @BeforeEach
    void setUp() {
        service = new StoreReviewService(storeReviewRepository, storeRepository, userRepository);
        userId = UUID.randomUUID();
        storeId = UUID.randomUUID();

        user = new User("Maria Oliveira", "maria@nuhmercado.local", "hash");
        ReflectionTestUtils.setField(user, "id", userId);

        store = new Store("Coop Centro", "Coop", null, "Av. Goiás, 10", "São Caetano do Sul", "SP", null, null);
        ReflectionTestUtils.setField(store, "id", storeId);
    }

    @Test
    void shouldMaskAuthorNamesForCommunityPrivacy() {
        assertThat(StoreReviewService.maskAuthorName("Maria Oliveira")).isEqualTo("Maria O.");
        assertThat(StoreReviewService.maskAuthorName("João Pedro da Silva")).isEqualTo("João S.");
        assertThat(StoreReviewService.maskAuthorName("Carlos")).isEqualTo("Carlos");
        assertThat(StoreReviewService.maskAuthorName("   ")).isEqualTo("Vizinho");
    }

    @Test
    void shouldCalculateOverallRatingAndCreateReview() {
        when(storeRepository.findById(storeId)).thenReturn(Optional.of(store));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(storeReviewRepository.findByStoreIdAndUserId(storeId, userId)).thenReturn(Optional.empty());
        when(storeReviewRepository.save(any(StoreReview.class))).thenAnswer(inv -> {
            StoreReview r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", UUID.randomUUID());
            return r;
        });

        StoreReviewItemResponse response = service.upsertMyReview(
                userId,
                storeId,
                new UpsertStoreReviewRequest(5, 4, 5, 4, "  Hortifruti sempre fresco!  ")
        );

        assertThat(response.overallRating()).isEqualByComparingTo("4.50");
        assertThat(response.authorDisplayName()).isEqualTo("Maria O.");
        assertThat(response.mine()).isTrue();
        assertThat(response.comment()).isEqualTo("Hortifruti sempre fresco!");
    }

    @Test
    void shouldUpdateExistingReviewInsteadOfDuplicating() {
        StoreReview existing = new StoreReview(store, user, 2, 2, 2, 2, "Antigo");
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());

        when(storeRepository.findById(storeId)).thenReturn(Optional.of(store));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(storeReviewRepository.findByStoreIdAndUserId(storeId, userId)).thenReturn(Optional.of(existing));
        when(storeReviewRepository.save(existing)).thenReturn(existing);

        StoreReviewItemResponse response = service.upsertMyReview(
                userId,
                storeId,
                new UpsertStoreReviewRequest(5, 5, 4, 4, "Reformaram o mercado!")
        );

        assertThat(response.overallRating()).isEqualByComparingTo("4.50");
        assertThat(response.comment()).isEqualTo("Reformaram o mercado!");
        verify(storeReviewRepository).save(existing);
    }
}
