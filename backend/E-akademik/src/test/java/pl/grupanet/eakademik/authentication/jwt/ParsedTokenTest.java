package pl.grupanet.eakademik.authentication.jwt;

import org.commons.Role;
import org.commons.users.UserId;
import org.junit.jupiter.api.Test;
import pl.grupanet.eakademik.authentication.Email;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ParsedTokenTest {

    @Test
    void shouldCreateParsedTokenWithValidComponents() {
        UserId userId = UserId.generate();
        Email email = new Email("student@example.com");

        ParsedToken parsedToken = new ParsedToken(userId, email, Role.RESIDENT);

        assertEquals(userId, parsedToken.userId());
        assertEquals(email, parsedToken.email());
        assertEquals(Role.RESIDENT, parsedToken.role());
    }

    @Test
    void shouldRejectNullComponents() {
        UserId userId = UserId.generate();
        Email email = new Email("student@example.com");

        assertThrows(NullPointerException.class, () -> new ParsedToken(null, email, Role.RESIDENT));
        assertThrows(NullPointerException.class, () -> new ParsedToken(userId, null, Role.RESIDENT));
        assertThrows(NullPointerException.class, () -> new ParsedToken(userId, email, null));
    }
}
