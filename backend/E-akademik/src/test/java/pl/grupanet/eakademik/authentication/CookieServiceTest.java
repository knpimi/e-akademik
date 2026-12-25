package pl.grupanet.eakademik.authentication;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CookieServiceTest {

    private final CookieService cookieService = new CookieService(false, "Lax");

    @Test
    void shouldCreateHttpOnlyJwtCookie() {
        Cookie cookie = cookieService.createJwtCookie("jwt-token-value", 3600);

        assertEquals("jwt_token", cookie.getName());
        assertEquals("jwt-token-value", cookie.getValue());
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
        assertEquals("/", cookie.getPath());
        assertEquals(3600, cookie.getMaxAge());
    }

    @Test
    void shouldCreateClearedCookieWhenMaxAgeIsZero() {
        Cookie cookie = cookieService.createJwtCookie(null, 0);

        assertEquals("jwt_token", cookie.getName());
        assertNull(cookie.getValue());
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
        assertEquals("/", cookie.getPath());
        assertEquals(0, cookie.getMaxAge());
    }

    @Test
    void shouldCreateSecureCookieWithStrictSameSite() {
        CookieService prodCookieService = new CookieService(true, "Strict");

        Cookie cookie = prodCookieService.createJwtCookie("prod-token", 3600);

        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.getSecure());
        assertEquals("Strict", cookie.getAttribute("SameSite"));
    }

    @Test
    void shouldAllowSameSiteNoneWhenSecureIsTrue() {
        CookieService crossSiteCookieService = new CookieService(true, "None");

        Cookie cookie = crossSiteCookieService.createJwtCookie("cross-site-token", 3600);

        assertTrue(cookie.getSecure());
        assertEquals("None", cookie.getAttribute("SameSite"));
    }

    @Test
    void shouldNormalizeSameSiteCaseAndWhitespace() {
        Cookie laxCookie = new CookieService(false, "  lax ").createJwtCookie("token", 3600);
        Cookie strictCookie = new CookieService(false, "STRICT").createJwtCookie("token", 3600);
        Cookie noneCookie = new CookieService(true, " nOnE ").createJwtCookie("token", 3600);

        assertEquals("Lax", laxCookie.getAttribute("SameSite"));
        assertEquals("Strict", strictCookie.getAttribute("SameSite"));
        assertEquals("None", noneCookie.getAttribute("SameSite"));
    }

    @Test
    void shouldRejectSameSiteNoneWhenSecureIsFalse() {
        assertThrows(IllegalArgumentException.class, () -> new CookieService(false, "None"));
        assertThrows(IllegalArgumentException.class, () -> new CookieService(false, " none "));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "Invalid", "Laxx", "Default"})
    void shouldRejectNullOrInvalidSameSite(String invalidSameSite) {
        assertThrows(IllegalArgumentException.class, () -> new CookieService(false, invalidSameSite));
    }
}
