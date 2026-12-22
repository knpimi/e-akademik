package pl.grupanet.eakademik.authentication;

import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class CookieService {

    private final boolean secure;
    private final String sameSite;

    public CookieService(@Value("${cookie.secure:false}") boolean secure, @Value("${cookie.same-site:Lax}") String sameSite) {
        if(sameSite == null) throw new IllegalArgumentException("SameSite cannot be null");

        switch(sameSite.trim().toLowerCase(Locale.ROOT)) {
            case "lax":
                sameSite = "Lax";
                break;
            case "strict":
                sameSite = "Strict";
                break;
            case "none":
                sameSite = "None";
                break;
            default:
                throw new IllegalArgumentException("Unknown same site: " + sameSite);
        }
        if(sameSite.equalsIgnoreCase("None") && !secure) throw new IllegalArgumentException("SameSite=None requires Secure=true");

        this.secure = secure;
        this.sameSite = sameSite;
    }

    public Cookie createJwtCookie(String token, int maxAgeSeconds) {
        Cookie cookie = new Cookie("jwt_token", token);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);
        cookie.setSecure(secure);
        cookie.setAttribute("SameSite", sameSite);
        return cookie;
    }
}
