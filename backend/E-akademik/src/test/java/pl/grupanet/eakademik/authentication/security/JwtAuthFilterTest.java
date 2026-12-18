package pl.grupanet.eakademik.authentication.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import org.commons.Role;
import org.commons.users.UserId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.grupanet.eakademik.authentication.Email;
import pl.grupanet.eakademik.authentication.jwt.ParsedToken;
import pl.grupanet.eakademik.authentication.jwt.TokenService;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class JwtAuthFilterTest {

    private TokenService tokenService;
    private FilterChain filterChain;
    private JwtAuthFilter jwtAuthFilter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        tokenService = mock(TokenService.class);
        filterChain = mock(FilterChain.class);
        jwtAuthFilter = new JwtAuthFilter(tokenService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAuthenticateFromBearerHeaderWithSingleTokenParse() throws ServletException, IOException {
        Email email = new Email("resident@example.com");
        UserId userId = UserId.generate();

        when(tokenService.parseToken("valid-bearer-token"))
                .thenReturn(new ParsedToken(userId, email, Role.RESIDENT));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-bearer-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertEquals(userId, authentication.getPrincipal());
        assertEquals(userId.toString(), authentication.getName());
        assertTrue(authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_RESIDENT")));
        verify(tokenService, times(1)).parseToken("valid-bearer-token");
        verifyNoMoreInteractions(tokenService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldFallbackToJwtCookieWhenAuthorizationHeaderIsMissing() throws ServletException, IOException {
        Email email = new Email("cookie@example.com");
        UserId userId = UserId.generate();

        when(tokenService.parseToken("cookie-token"))
                .thenReturn(new ParsedToken(userId, email, Role.STAFF));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("jwt_token", "cookie-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertEquals(userId, authentication.getPrincipal());
        assertEquals(userId.toString(), authentication.getName());
        assertTrue(authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_STAFF")));
        verify(tokenService, times(1)).parseToken("cookie-token");
        verifyNoMoreInteractions(tokenService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldPreferBearerHeaderOverJwtCookieWhenBothArePresent() throws ServletException, IOException {
        Email bearerEmail = new Email("bearer@example.com");
        UserId bearerUserId = UserId.generate();

        when(tokenService.parseToken("bearer-token"))
                .thenReturn(new ParsedToken(bearerUserId, bearerEmail, Role.ADMIN));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer bearer-token");
        request.setCookies(new Cookie("jwt_token", "cookie-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertEquals(bearerUserId, authentication.getPrincipal());
        assertTrue(authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
        verify(tokenService, times(1)).parseToken("bearer-token");
        verify(tokenService, never()).parseToken("cookie-token");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldFallbackToCookieWhenAuthorizationHeaderIsNotBearer() throws ServletException, IOException {
        Email email = new Email("cookie.basic@example.com");
        UserId userId = UserId.generate();

        when(tokenService.parseToken("cookie-token"))
                .thenReturn(new ParsedToken(userId, email, Role.RESIDENT));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz");
        request.setCookies(new Cookie("jwt_token", "cookie-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertEquals(userId, authentication.getPrincipal());
        verify(tokenService, times(1)).parseToken("cookie-token");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldNotAuthenticateWhenBearerTokenIsInvalid() throws ServletException, IOException {
        when(tokenService.parseToken("invalid-token")).thenThrow(new JwtException("Invalid token"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer invalid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldNotAuthenticateWhenTokenClaimsAreInvalid() throws ServletException, IOException {
        when(tokenService.parseToken("missing-claims-token"))
                .thenThrow(new IllegalArgumentException("Invalid token"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer missing-claims-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldNotAuthenticateWhenNoHeaderAndNoCookie() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(tokenService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldNotOverrideExistingAuthentication() throws ServletException, IOException {
        Authentication existingAuth = new UsernamePasswordAuthenticationToken(
                UserId.generate(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        SecurityContextHolder.getContext().setAuthentication(existingAuth);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer bearer-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertSame(existingAuth, SecurityContextHolder.getContext().getAuthentication());
        verify(tokenService, never()).parseToken(any());
        verify(filterChain).doFilter(request, response);
    }
}
