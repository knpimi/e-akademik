package pl.grupanet.eakademik.authentication.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.commons.Role;
import org.commons.users.UserId;
import pl.grupanet.eakademik.authentication.Email;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

class AppJwtService implements TokenService {

    private final SecretKey key;
    private final long expiration;

    AppJwtService(String secret, long expiration) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.expiration = expiration;
    }

    @Override
    public String generateToken(UserId userId, Email email, Role role) {
        return Jwts.builder()
                .subject(email.toString())
                .claim("userId", userId.toString())
                .claim("role", role.name())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key)
                .compact();
    }

    @Override
    public ParsedToken parseToken(String token) {
        Claims claims = extractAllClaims(token);
        Date expiration = claims.getExpiration();
        if (expiration == null || !expiration.after(new Date())) {
            throw new IllegalArgumentException("Invalid token");
        }

        String rawEmail = claims.getSubject();
        String rawId = claims.get("userId", String.class);
        String rawRole = claims.get("role", String.class);
        if (rawEmail == null || rawId == null || rawRole == null) {
            throw new IllegalArgumentException("Invalid token");
        }

        return new ParsedToken(
                new UserId(UUID.fromString(rawId)),
                new Email(rawEmail),
                Role.valueOf(rawRole)
        );
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
