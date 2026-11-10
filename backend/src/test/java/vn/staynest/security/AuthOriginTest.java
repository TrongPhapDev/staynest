package vn.staynest.security;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.*;

import tools.jackson.databind.json.JsonMapper;

import java.util.Set;

@ExtendWith(MockitoExtension.class)
class AuthOriginTest {
    int call(String origin, String referer, boolean cookie, String fetchSite) throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/guest/refresh");
        if (origin != null) request.addHeader("Origin", origin);
        if (referer != null) request.addHeader("Referer", referer);
        if (cookie) request.setCookies(new Cookie("refresh_token", "test-cookie"));
        if (fetchSite != null) request.addHeader("Sec-Fetch-Site", fetchSite);
        var response = new MockHttpServletResponse();
        new AuthOriginFilter(Set.of("http://localhost:3001"), JsonMapper.builder().build())
                .doFilter(
                        request,
                        response,
                        (req, res) ->
                                ((jakarta.servlet.http.HttpServletResponse) res).setStatus(204));
        return response.getStatus();
    }

    @Test
    void validOriginAllowsCookieRequest() throws Exception {
        assertEquals(204, call("http://localhost:3001", null, true, "same-origin"));
    }

    @Test
    void trustedRefererIsFallbackWhenOriginAbsent() throws Exception {
        assertEquals(204, call(null, "http://localhost:3001/account?x=1", true, null));
    }

    @Test
    void untrustedOriginCannotUseTrustedRefererToBypass() throws Exception {
        assertEquals(403, call("https://evil.test", "http://localhost:3001/account", true, null));
    }

    @Test
    void nullOriginIsRejected() throws Exception {
        assertEquals(403, call("null", null, true, null));
    }

    @Test
    void missingSourceWithCookieIsRejected() throws Exception {
        assertEquals(403, call(null, null, true, null));
    }

    @Test
    void missingSourceWithBrowserMetadataIsRejected() throws Exception {
        assertEquals(403, call(null, null, false, "cross-site"));
    }

    @Test
    void cookieFreeNonBrowserRequestRemainsAllowed() throws Exception {
        assertEquals(204, call(null, null, false, null));
    }

    @Test
    void originPathUserInfoSuffixAndWrongPortAreRejected() throws Exception {
        for (String bad :
                Set.of(
                        "http://localhost:3001/path",
                        "http://localhost:3001.evil.test",
                        "http://localhost:3002",
                        "http://localhost:3001@evil.test",
                        "http://localhost:3001#fragment"))
            assertEquals(403, call(bad, null, true, null), bad);
    }

    @Test
    void wildcardOrEmptyConfigFailsFast() {
        assertThrows(IllegalArgumentException.class, () -> SecurityConfig.configuredOrigins("*"));
        assertThrows(IllegalArgumentException.class, () -> SecurityConfig.configuredOrigins(""));
    }

    @Test
    void defaultPortIsCanonicalized() {
        assertEquals(
                Set.of("https://example.test"),
                SecurityConfig.configuredOrigins("https://example.test:443"));
    }
}
