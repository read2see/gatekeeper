package com.ga.gatekeeper.security;

import com.ga.gatekeeper.config.GatewayProperties;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Stateless JWT authentication from the {@code access_token} HttpOnly cookie.
 *
 * <p><strong>Authority source:</strong> trusts signed {@code platformRoles} claim values embedded at
 * login/token issuance (loaded from {@code USER_PLATFORM_ROLES} in Phase 4). Does not reload roles
 * from the database on each request — re-login is required for assignment changes to take effect.
 */
@Component
public class JwtRequestFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final GatewayProperties gatewayProperties;

    public JwtRequestFilter(JwtUtils jwtUtils, GatewayProperties gatewayProperties) {
        this.jwtUtils = jwtUtils;
        this.gatewayProperties = gatewayProperties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return gatewayProperties.matchesRequestPath(request.getServletPath(), request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        extractAccessToken(request).ifPresent(token -> {
            try {
                JwtUtils.JwtClaims claims = jwtUtils.parseAndValidate(token);
                SecurityContextHolder.getContext().setAuthentication(toAuthentication(claims));
            } catch (JwtException | IllegalArgumentException ignored) {
                SecurityContextHolder.clearContext();
            }
        });

        filterChain.doFilter(request, response);
    }

    private Optional<String> extractAccessToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> JwtUtils.ACCESS_TOKEN_COOKIE_NAME.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank())
                .findFirst();
    }

    private static UsernamePasswordAuthenticationToken toAuthentication(JwtUtils.JwtClaims claims) {
        List<SimpleGrantedAuthority> authorities = claims.platformRoleCodes().stream()
                .map(code -> new SimpleGrantedAuthority("ROLE_" + code))
                .toList();

        return new UsernamePasswordAuthenticationToken(claims.email(), null, authorities);
    }
}
