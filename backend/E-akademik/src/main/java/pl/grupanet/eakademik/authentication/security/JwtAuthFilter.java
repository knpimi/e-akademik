package pl.grupanet.eakademik.authentication.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import pl.grupanet.eakademik.authentication.jwt.ParsedToken;
import pl.grupanet.eakademik.authentication.jwt.TokenService;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

@Slf4j
class JwtAuthFilter extends OncePerRequestFilter {

    private final TokenService tokenService;

    public JwtAuthFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String authorizationToken = extractToken(request);

        if (authorizationToken != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                ParsedToken parsedToken = tokenService.parseToken(authorizationToken);
                if (parsedToken != null && parsedToken.userId() != null && parsedToken.role() != null) {
                    SimpleGrantedAuthority authority =
                            new SimpleGrantedAuthority("ROLE_" + parsedToken.role().name());
                    SecurityContextHolder.getContext().setAuthentication(
                            new UsernamePasswordAuthenticationToken(parsedToken.userId(), null, List.of(authority))
                    );
                }
            } catch (JwtException | IllegalArgumentException e) {
                log.warn("Invalid JWT: {}", e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        String authorizationToken = null;

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String normalizedToken = authHeader.substring(7).trim();
            if (!normalizedToken.isBlank()) {
                return normalizedToken;
            }
        }
        Cookie[] cookies = request.getCookies();

        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (Objects.equals(cookie.getName(), "jwt_token")) {
                    authorizationToken = cookie.getValue();
                    break;
                }
            }
        }
        return authorizationToken;
    }
}
