package com.ga.gatekeeper.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Token provider for HS256 JWTs and {@code access_token} HttpOnly cookie helpers.
 *
 * <p>Configuration is bound from profile properties (e.g. {@code application-dev.properties})
 * via {@link JwtProperties} and {@link CookieProperties}, not raw {@code @Value} fields.
 */
@Component
public class JwtUtils {

    private static final int MIN_SECRET_BYTES = 32;

    public static final String ACCESS_TOKEN_COOKIE_NAME = "access_token";

    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_PLATFORM_ROLES = "platformRoles";

    private final SecretKey signingKey;
    private final long expirationMs;
    private final String issuer;
    private final boolean cookieSecure;

    public JwtUtils(JwtProperties jwtProperties, CookieProperties cookieProperties) {
        String secret = jwtProperties.getSecret();
        validateSecret(secret);

        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = jwtProperties.getExpirationMs();
        this.issuer = jwtProperties.getIssuer();
        this.cookieSecure = cookieProperties.isSecure();
    }

    /**
     * Unit tests only — builds property objects without Spring context.
     */
    public static JwtUtils forTests(String secret, long expirationMs, boolean cookieSecure) {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret(secret);
        jwtProperties.setExpirationMs(expirationMs);
        jwtProperties.setIssuer("gatekeeper-test");

        CookieProperties cookieProperties = new CookieProperties();
        cookieProperties.setSecure(cookieSecure);

        return new JwtUtils(jwtProperties, cookieProperties);
    }

    public String generateToken(UUID userId, String email, List<String> platformRoleCodes) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(expirationMs);

        return Jwts.builder()
                .issuer(issuer)
                .subject(email)
                .claim(CLAIM_USER_ID, userId.toString())
                .claim(CLAIM_EMAIL, email)
                .claim(CLAIM_PLATFORM_ROLES, platformRoleCodes == null ? List.of() : platformRoleCodes)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    public JwtClaims parseAndValidate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        return new JwtClaims(
                UUID.fromString(claims.get(CLAIM_USER_ID, String.class)),
                claims.get(CLAIM_EMAIL, String.class),
                readPlatformRoleCodes(claims)
        );
    }

    public ResponseCookie buildAuthCookie(String token) {
        return ResponseCookie.from(ACCESS_TOKEN_COOKIE_NAME, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofMillis(expirationMs))
                .build();
    }

    public ResponseCookie clearAuthCookie() {
        return ResponseCookie.from(ACCESS_TOKEN_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
    }

    private static void validateSecret(String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "jwt.secret must be at least " + MIN_SECRET_BYTES + " bytes for HS256"
            );
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> readPlatformRoleCodes(Claims claims) {
        List<String> roles = claims.get(CLAIM_PLATFORM_ROLES, List.class);
        return roles == null ? List.of() : List.copyOf(roles);
    }

    public record JwtClaims(UUID userId, String email, List<String> platformRoleCodes) {
    }
}
