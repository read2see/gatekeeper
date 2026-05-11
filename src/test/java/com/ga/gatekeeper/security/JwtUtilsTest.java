package com.ga.gatekeeper.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilsTest {

    private static final String SECRET = "test-jwt-secret-must-be-at-least-32-bytes!!";
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = JwtUtils.forTests(SECRET, 3_600_000L, false);
    }

    @Test
    @DisplayName("Should reject jwt.secret shorter than 256 bits")
    void shouldRejectShortSecret() {
        assertThatThrownBy(() -> JwtUtils.forTests("too-short", 3_600_000L, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jwt.secret");
    }

    @Test
    @DisplayName("Should round-trip userId, email, and platform role codes in JWT claims")
    void shouldRoundTripTokenClaims() {
        String token = jwtUtils.generateToken(
                USER_ID,
                "admin@example.com",
                List.of("PLATFORM_ADMIN")
        );

        JwtUtils.JwtClaims claims = jwtUtils.parseAndValidate(token);

        assertThat(claims.userId()).isEqualTo(USER_ID);
        assertThat(claims.email()).isEqualTo("admin@example.com");
        assertThat(claims.platformRoleCodes()).containsExactly("PLATFORM_ADMIN");
    }

    @Test
    @DisplayName("Should round-trip empty platform role codes list")
    void shouldRoundTripEmptyPlatformRoles() {
        String token = jwtUtils.generateToken(USER_ID, "user@example.com", List.of());

        JwtUtils.JwtClaims claims = jwtUtils.parseAndValidate(token);

        assertThat(claims.platformRoleCodes()).isEmpty();
    }

    @Test
    @DisplayName("Should reject expired token")
    void shouldRejectExpiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String expiredToken = Jwts.builder()
                .issuer("gatekeeper-test")
                .subject("user@example.com")
                .claim(JwtUtils.CLAIM_USER_ID, USER_ID.toString())
                .claim(JwtUtils.CLAIM_EMAIL, "user@example.com")
                .claim(JwtUtils.CLAIM_PLATFORM_ROLES, List.of())
                .issuedAt(new Date(System.currentTimeMillis() - 10_000))
                .expiration(new Date(System.currentTimeMillis() - 5_000))
                .signWith(key)
                .compact();

        assertThatThrownBy(() -> jwtUtils.parseAndValidate(expiredToken))
                .isInstanceOf(io.jsonwebtoken.ExpiredJwtException.class);
    }

    @Test
    @DisplayName("Should reject tampered token")
    void shouldRejectTamperedToken() {
        String token = jwtUtils.generateToken(USER_ID, "user@example.com", List.of());
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertThatThrownBy(() -> jwtUtils.parseAndValidate(tampered))
                .isInstanceOf(io.jsonwebtoken.JwtException.class);
    }

    @Test
    @DisplayName("Should reject token with wrong issuer")
    void shouldRejectWrongIssuer() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String wrongIssuerToken = Jwts.builder()
                .issuer("wrong-issuer")
                .subject("user@example.com")
                .claim(JwtUtils.CLAIM_USER_ID, USER_ID.toString())
                .claim(JwtUtils.CLAIM_EMAIL, "user@example.com")
                .claim(JwtUtils.CLAIM_PLATFORM_ROLES, List.of())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(key)
                .compact();

        assertThatThrownBy(() -> jwtUtils.parseAndValidate(wrongIssuerToken))
                .isInstanceOf(io.jsonwebtoken.JwtException.class);
    }

    @Test
    @DisplayName("Should build HttpOnly Lax auth cookie with configured max age")
    void shouldBuildAuthCookie() {
        ResponseCookie cookie = jwtUtils.buildAuthCookie("signed-jwt");

        assertThat(cookie.getName()).isEqualTo(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);
        assertThat(cookie.getValue()).isEqualTo("signed-jwt");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isFalse();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getMaxAge()).hasSeconds(3_600);
    }

    @Test
    @DisplayName("Should respect app.cookie.secure when building auth cookie")
    void shouldRespectSecureFlag() {
        JwtUtils secureJwtUtils = JwtUtils.forTests(SECRET, 3_600_000L, true);

        ResponseCookie cookie = secureJwtUtils.buildAuthCookie("signed-jwt");

        assertThat(cookie.isSecure()).isTrue();
    }

    @Test
    @DisplayName("Should clear auth cookie with Max-Age=0")
    void shouldClearAuthCookie() {
        ResponseCookie cookie = jwtUtils.clearAuthCookie();

        assertThat(cookie.getName()).isEqualTo(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);
        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getMaxAge()).hasSeconds(0);
        assertThat(cookie.isHttpOnly()).isTrue();
    }
}
