package com.nuhmercado.api.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nuhmercado.api.shared.error.UnauthorizedException;
import com.nuhmercado.api.user.domain.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final String SECRET = "test-only-nuhmercado-jwt-secret-key-at-least-32-bytes-long";
    private JwtService jwtService;
    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties("nuhmercado-api", SECRET, 900, 3600);
        jwtService = new JwtService(properties);
        user = new User("Maria Silva", "maria@example.com", "hashed-password");
        userId = UUID.randomUUID();
        ReflectionTestUtils.setField(user, "id", userId);
    }

    @Test
    void shouldGenerateAndParseAccessToken() {
        String accessToken = jwtService.generateAccessToken(user);

        AuthenticatedUser parsed = jwtService.parseAccessToken(accessToken);

        assertThat(parsed.id()).isEqualTo(userId);
        assertThat(parsed.email()).isEqualTo("maria@example.com");
    }

    @Test
    void shouldGenerateAndParseRefreshToken() {
        String refreshToken = jwtService.generateRefreshToken(user);

        UUID parsedId = jwtService.parseRefreshToken(refreshToken);

        assertThat(parsedId).isEqualTo(userId);
    }

    @Test
    void shouldRejectRefreshTokenWhenParsingAsAccessToken() {
        String refreshToken = jwtService.generateRefreshToken(user);

        assertThatThrownBy(() -> jwtService.parseAccessToken(refreshToken))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldRejectAccessTokenWhenParsingAsRefreshToken() {
        String accessToken = jwtService.generateAccessToken(user);

        assertThatThrownBy(() -> jwtService.parseRefreshToken(accessToken))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldRejectTamperedToken() {
        String accessToken = jwtService.generateAccessToken(user);
        String tampered = accessToken.substring(0, accessToken.length() - 2) + "xx";

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldRejectExpiredToken() {
        Instant past = Instant.now().minusSeconds(60);
        String expired = Jwts.builder()
                .issuer("nuhmercado-api")
                .subject(userId.toString())
                .claim("type", "access")
                .claim("email", "maria@example.com")
                .issuedAt(Date.from(past.minusSeconds(60)))
                .expiration(Date.from(past))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertThatThrownBy(() -> jwtService.parseAccessToken(expired))
                .isInstanceOf(UnauthorizedException.class);
    }
}
