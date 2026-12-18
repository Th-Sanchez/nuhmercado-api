package com.nuhmercado.api.user.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nuhmercado.api.shared.error.GlobalExceptionHandler;
import com.nuhmercado.api.shared.security.JwtAuthenticationFilter;
import com.nuhmercado.api.shared.security.JwtProperties;
import com.nuhmercado.api.shared.security.JwtService;
import com.nuhmercado.api.shared.security.RestAuthenticationEntryPoint;
import com.nuhmercado.api.shared.security.SecurityConfig;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.dto.UserProfileResponse;
import com.nuhmercado.api.user.service.AuthService;
import com.nuhmercado.api.user.service.UserService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({AuthController.class, UserController.class})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        GlobalExceptionHandler.class,
        AuthAndUserWebMvcTest.JwtTestConfig.class
})
class AuthAndUserWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        user = new User("Ana Souza", "ana@example.com", "$2a$10$secretHash");
        userId = UUID.randomUUID();
        ReflectionTestUtils.setField(user, "id", userId);
    }

    @Test
    void shouldRejectUnauthenticatedRequestToProtectedRoute() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/v1/users/me"));
    }

    @Test
    void shouldRejectRefreshTokenUsedAsBearerAccessToken() throws Exception {
        String refreshToken = jwtService.generateRefreshToken(user);

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldReturnProfileWhenAccessTokenIsValidAndNeverExposePasswordHash() throws Exception {
        String accessToken = jwtService.generateAccessToken(user);
        UserProfileResponse profile = new UserProfileResponse(
                userId,
                "Ana Souza",
                "ana@example.com",
                null,
                null,
                new BigDecimal("1.50"),
                new BigDecimal("0.00"),
                new BigDecimal("5.00"),
                new BigDecimal("20.00"),
                Instant.now(),
                Instant.now()
        );
        when(userService.getProfile(any(UUID.class))).thenReturn(profile);

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password_hash").doesNotExist());
    }

    @Test
    void shouldReturnValidationErrorsOnInvalidRegisterPayload() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"email-invalido\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));
    }

    @TestConfiguration
    static class JwtTestConfig {
        @Bean
        JwtProperties jwtProperties() {
            return new JwtProperties(
                    "nuhmercado-api",
                    "test-only-nuhmercado-jwt-secret-key-at-least-32-bytes-long",
                    900,
                    3600
            );
        }

        @Bean
        JwtService jwtService(JwtProperties properties) {
            return new JwtService(properties);
        }
    }
}
