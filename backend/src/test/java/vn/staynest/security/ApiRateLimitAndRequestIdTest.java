package vn.staynest.security;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class ApiRateLimitAndRequestIdTest {

    @Test
    void requestIdFilterGeneratesAndEchoesSafeHeader() throws Exception {
        var filter = new RequestIdFilter();

        var req1 = new MockHttpServletRequest("GET", "/api/v1/public/amenities");
        var res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, new MockFilterChain());
        assertNotNull(res1.getHeader(RequestIdFilter.HEADER));
        assertNull(MDC.get(RequestIdFilter.MDC_KEY));

        var req2 = new MockHttpServletRequest("GET", "/api/v1/public/amenities");
        req2.addHeader(RequestIdFilter.HEADER, "trace-staynest-12345");
        var res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, new MockFilterChain());
        assertEquals("trace-staynest-12345", res2.getHeader(RequestIdFilter.HEADER));

        var reqBad = new MockHttpServletRequest("GET", "/api/v1/public/amenities");
        reqBad.addHeader(RequestIdFilter.HEADER, "bad\r\ninjection");
        var resBad = new MockHttpServletResponse();
        filter.doFilter(reqBad, resBad, new MockFilterChain());
        assertNotEquals("bad\r\ninjection", resBad.getHeader(RequestIdFilter.HEADER));
    }

    @Test
    void rateLimitFilterBlocksExcessAuthLoginAndReturns429WithRetryAfter() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-11-28T00:00:00Z"), ZoneOffset.UTC);
        var filter = new ApiRateLimitFilter(true, 2, 3, JsonMapper.builder().build(), clock);

        for (int i = 0; i < 2; i++) {
            var req = new MockHttpServletRequest("POST", ApiPaths.AUTH_GUEST + "/login");
            req.setRemoteAddr("10.0.0.5");
            var res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertEquals(200, res.getStatus());
            assertEquals("2", res.getHeader("X-RateLimit-Limit"));
        }

        var blockedReq = new MockHttpServletRequest("POST", ApiPaths.AUTH_GUEST + "/login");
        blockedReq.setRemoteAddr("10.0.0.5");
        var blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());
        assertEquals(429, blockedRes.getStatus());
        assertNotNull(blockedRes.getHeader("Retry-After"));
        assertTrue(blockedRes.getContentAsString().contains("Quá nhiều yêu cầu"));

        // Different IP is unaffected
        var otherIpReq = new MockHttpServletRequest("POST", ApiPaths.AUTH_GUEST + "/login");
        otherIpReq.setRemoteAddr("10.0.0.6");
        var otherIpRes = new MockHttpServletResponse();
        filter.doFilter(otherIpReq, otherIpRes, new MockFilterChain());
        assertEquals(200, otherIpRes.getStatus());
    }

    @Test
    void rateLimitFilterSkipsGetRequests() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-11-28T00:00:00Z"), ZoneOffset.UTC);
        var filter = new ApiRateLimitFilter(true, 1, 1, JsonMapper.builder().build(), clock);

        for (int i = 0; i < 5; i++) {
            var req = new MockHttpServletRequest("GET", ApiPaths.PUBLIC + "/properties");
            req.setRemoteAddr("10.0.0.9");
            var res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertEquals(200, res.getStatus());
        }
    }
}
