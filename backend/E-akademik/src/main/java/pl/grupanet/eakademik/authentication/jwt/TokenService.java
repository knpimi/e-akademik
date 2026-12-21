package pl.grupanet.eakademik.authentication.jwt;

import org.commons.Role;
import org.commons.users.UserId;
import pl.grupanet.eakademik.authentication.Email;

public interface TokenService {
    String generateToken(UserId userId, Email email, Role role);

    ParsedToken parseToken(String token);
}
