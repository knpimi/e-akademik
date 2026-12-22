package pl.grupanet.eakademik.authentication.jwt;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.commons.Role;
import org.commons.users.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.authentication.Email;

import javax.crypto.SecretKey;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class AppJwtServiceTest {

    private static final String TEST_SECRET = "dGhpcy1pcy1hLXRlc3Qtc2VjcmV0LWtleS1mb3ItdW5pdC10ZXN0cy0yNTYtYml0cw==";
    private static final String OTHER_SECRET = "YW5vdGhlci10ZXN0LXNlY3JldC1rZXktZm9yLXVuaXQtdGVzdHMtMjU2LWJpdHM=";
    private static final long EXPIRATION_MS = 60_000L;

    private AppJwtService jwtService;
    private SecretKey signingKey;
    private UserId userId;
    private Email email;

    @BeforeEach
    void setUp() {
        jwtService = new AppJwtService(TEST_SECRET, EXPIRATION_MS);
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        userId = UserId.generate();
        email = new Email("student@example.com");
    }

    @Test
    void shouldGenerateAndParseValidTokenInSinglePass() {
        String token = jwtService.generateToken(userId, email, Role.RESIDENT);

        assertNotNull(token);
        ParsedToken parsed = jwtService.parseToken(token);
        assertEquals(userId, parsed.userId());
        assertEquals(email, parsed.email());
        assertEquals(Role.RESIDENT, parsed.role());
    }

    @Test
    void shouldThrowJwtExceptionWhenTokenIsExpired() {
        AppJwtService expiredJwtService = new AppJwtService(TEST_SECRET, -1_000L);
        String expiredToken = expiredJwtService.generateToken(userId, email, Role.RESIDENT);

        assertThrows(JwtException.class, () -> jwtService.parseToken(expiredToken));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenExpirationClaimIsMissing() {
        String tokenWithoutExpiration = Jwts.builder()
                .subject(email.toString())
                .claim("userId", userId.toString())
                .claim("role", Role.RESIDENT.name())
                .issuedAt(new Date())
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tokenWithoutExpiration));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenUserIdClaimIsMissing() {
        String tokenWithoutUserId = Jwts.builder()
                .subject(email.toString())
                .claim("role", Role.RESIDENT.name())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_MS))
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tokenWithoutUserId));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenUserIdClaimIsNotValidUuid() {
        String tokenWithInvalidUserId = Jwts.builder()
                .subject(email.toString())
                .claim("userId", "not-a-uuid")
                .claim("role", Role.RESIDENT.name())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_MS))
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tokenWithInvalidUserId));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenRoleClaimIsMissing() {
        String tokenWithoutRole = Jwts.builder()
                .subject(email.toString())
                .claim("userId", userId.toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_MS))
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tokenWithoutRole));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenRoleClaimIsInvalid() {
        String tokenWithInvalidRole = Jwts.builder()
                .subject(email.toString())
                .claim("userId", userId.toString())
                .claim("role", "UNKNOWN_ROLE")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_MS))
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tokenWithInvalidRole));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenSubjectClaimIsMissing() {
        String tokenWithoutSubject = Jwts.builder()
                .claim("userId", userId.toString())
                .claim("role", Role.RESIDENT.name())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_MS))
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseToken(tokenWithoutSubject));
    }

    @Test
    void shouldThrowJwtExceptionWhenTokenIsMalformed() {
        assertThrows(JwtException.class, () -> jwtService.parseToken("not.a.valid.jwt"));
    }

    @Test
    void shouldThrowJwtExceptionWhenTokenIsSignedWithDifferentSecret() {
        AppJwtService otherJwtService = new AppJwtService(OTHER_SECRET, EXPIRATION_MS);
        String foreignToken = otherJwtService.generateToken(userId, email, Role.ADMIN);

        assertThrows(JwtException.class, () -> jwtService.parseToken(foreignToken));
    }

    @Test
    void shouldRejectNullComponentsInParsedToken() {
        assertThrows(NullPointerException.class, () -> new ParsedToken(null, email, Role.RESIDENT));
        assertThrows(NullPointerException.class, () -> new ParsedToken(userId, null, Role.RESIDENT));
        assertThrows(NullPointerException.class, () -> new ParsedToken(userId, email, null));
    }
}
