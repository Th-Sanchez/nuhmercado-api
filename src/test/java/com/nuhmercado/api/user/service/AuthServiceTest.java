package com.nuhmercado.api.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.UnauthorizedException;
import com.nuhmercado.api.shared.security.JwtProperties;
import com.nuhmercado.api.shared.security.JwtService;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.LoginRequest;
import com.nuhmercado.api.user.dto.RefreshTokenRequest;
import com.nuhmercado.api.user.dto.RegisterRequest;
import com.nuhmercado.api.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(new JwtProperties(
                "nuhmercado-api",
                "test-only-nuhmercado-jwt-secret-key-at-least-32-bytes-long",
                900,
                3600
        ));
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void shouldRegisterUserWithNormalizedEmailAndBcryptHash() {
        when(userRepository.existsByEmailIgnoreCase("joao@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        AuthResponse response = authService.register(new RegisterRequest("  João Silva  ", "  JOAO@Example.com ", "senhaSegura123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User persisted = captor.getValue();

        assertThat(persisted.getName()).isEqualTo("João Silva");
        assertThat(persisted.getEmail()).isEqualTo("joao@example.com");
        assertThat(persisted.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("senhaSegura123", persisted.getPasswordHash())).isTrue();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().email()).isEqualTo("joao@example.com");
    }

    @Test
    void shouldRejectDuplicateEmailOnRegister() {
        when(userRepository.existsByEmailIgnoreCase("joao@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("João", "JOAO@example.com", "senhaSegura123")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldLoginWithValidCredentials() {
        User existing = new User("João Silva", "joao@example.com", passwordEncoder.encode("senhaSegura123"));
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        when(userRepository.findByEmailIgnoreCase("joao@example.com")).thenReturn(Optional.of(existing));

        AuthResponse response = authService.login(new LoginRequest("JOAO@example.com", "senhaSegura123"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().id()).isEqualTo(existing.getId());
    }

    @Test
    void shouldRejectLoginWithWrongPassword() {
        User existing = new User("João Silva", "joao@example.com", passwordEncoder.encode("senhaSegura123"));
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        when(userRepository.findByEmailIgnoreCase("joao@example.com")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> authService.login(new LoginRequest("joao@example.com", "senhaErrada")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldRefreshTokensWhenRefreshTokenIsValid() {
        User existing = new User("João Silva", "joao@example.com", passwordEncoder.encode("senhaSegura123"));
        UUID userId = UUID.randomUUID();
        ReflectionTestUtils.setField(existing, "id", userId);
        String validRefreshToken = jwtService.generateRefreshToken(existing);
        when(userRepository.findById(userId)).thenReturn(Optional.of(existing));

        AuthResponse response = authService.refresh(new RefreshTokenRequest(validRefreshToken));

        assertThat(response.user().id()).isEqualTo(userId);
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
    }

    @Test
    void shouldRejectRefreshWhenUserDoesNotExist() {
        User existing = new User("João Silva", "joao@example.com", passwordEncoder.encode("senhaSegura123"));
        UUID userId = UUID.randomUUID();
        ReflectionTestUtils.setField(existing, "id", userId);
        String validRefreshToken = jwtService.generateRefreshToken(existing);
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(validRefreshToken)))
                .isInstanceOf(UnauthorizedException.class);
    }
}
