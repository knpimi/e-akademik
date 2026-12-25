package pl.grupanet.eakademik.authentication.security;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Arrays;
import java.util.UUID;

public final class CsrfTestSupport {

    private CsrfTestSupport() {
    }

    public static RequestPostProcessor doubleSubmitCsrf() {
        return request -> {
            String token = UUID.randomUUID().toString();
            Cookie xsrfCookie = new Cookie("XSRF-TOKEN", token);
            Cookie[] existingCookies = request.getCookies();
            if (existingCookies == null || existingCookies.length == 0) {
                request.setCookies(xsrfCookie);
            } else {
                Cookie[] combined = Arrays.copyOf(existingCookies, existingCookies.length + 1);
                combined[existingCookies.length] = xsrfCookie;
                request.setCookies(combined);
            }
            request.addHeader("X-XSRF-TOKEN", token);
            return request;
        };
    }
}
