package com.nuhmercado.api.user.service;

import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.dto.UpdateUserProfileRequest;
import com.nuhmercado.api.user.dto.UserProfileResponse;
import com.nuhmercado.api.user.repository.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId) {
        User user = findUserOrThrow(userId);
        return UserProfileResponse.from(user);
    }

    @Transactional
    public UserProfileResponse updateProfile(UUID userId, UpdateUserProfileRequest request) {
        User user = findUserOrThrow(userId);

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.length() < 2) {
                throw new IllegalArgumentException("Nome deve ter pelo menos 2 caracteres.");
            }
            user.setName(trimmedName);
        }
        if (request.defaultLatitude() != null) {
            user.setDefaultLatitude(request.defaultLatitude());
        }
        if (request.defaultLongitude() != null) {
            user.setDefaultLongitude(request.defaultLongitude());
        }
        if ((user.getDefaultLatitude() == null) != (user.getDefaultLongitude() == null)) {
            throw new IllegalArgumentException(
                    "Informe latitude e longitude juntas para definir sua localização padrão."
            );
        }
        if (request.costPerKm() != null) {
            user.setCostPerKm(request.costPerKm());
        }
        if (request.timePenaltyPerMin() != null) {
            user.setTimePenaltyPerMin(request.timePenaltyPerMin());
        }
        if (request.maxRadiusKm() != null) {
            user.setMaxRadiusKm(request.maxRadiusKm());
        }
        if (request.minSplitSavings() != null) {
            user.setMinSplitSavings(request.minSplitSavings());
        }

        User saved = userRepository.save(user);
        return UserProfileResponse.from(saved);
    }

    private User findUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }
}
