package com.ga.gatekeeper.security;

import com.ga.gatekeeper.config.GatewayProperties;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtRequestFilterTest {

    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private FilterChain filterChain;

    private JwtRequestFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtRequestFilter(jwtUtils, new GatewayProperties());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should authenticate request when access_token cookie is valid")
    void shouldAuthenticateWithValidCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.setCookies(new jakarta.servlet.http.Cookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, "valid-jwt"));

        when(jwtUtils.parseAndValidate("valid-jwt"))
                .thenReturn(new JwtUtils.JwtClaims(USER_ID, "admin@example.com", List.of("PLATFORM_ADMIN")));

        filter.doFilter(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("admin@example.com");
        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_PLATFORM_ADMIN");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should leave request anonymous when access_token cookie is missing")
    void shouldRemainAnonymousWithoutCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtUtils);
    }

    @Test
    @DisplayName("Should leave request anonymous when access_token cookie is invalid")
    void shouldRemainAnonymousWithInvalidCookie() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new jakarta.servlet.http.Cookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, "bad-jwt"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtUtils.parseAndValidate("bad-jwt"))
                .thenThrow(new io.jsonwebtoken.JwtException("invalid"));

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should not overwrite existing SecurityContext authentication")
    void shouldNotOverwriteExistingAuthentication() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "existing@example.com",
                        null,
                        List.of()
                )
        );

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new jakarta.servlet.http.Cookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, "valid-jwt"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("existing@example.com");
        verifyNoInteractions(jwtUtils);
    }
}
