package pl.grupanet.eakademik.authentication.jwt;

import lombok.NonNull;
import org.commons.Role;
import org.commons.users.UserId;
import pl.grupanet.eakademik.authentication.Email;

public record ParsedToken(
        @NonNull UserId userId,
        @NonNull Email email,
        @NonNull Role role
) {
}
