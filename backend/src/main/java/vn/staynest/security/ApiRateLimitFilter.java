package vn.staynest.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;
import vn.staynest.dto.ApiResponse;

public class ApiRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_BUCKETS = 10_000;

    private final boolean enabled;
    private final int authLimitPerMin;
    private final int bookingLimitPerMin;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final ConcurrentHashMap<String, WindowCounter> buckets = new ConcurrentHashMap<>();

    public ApiRateLimitFilter(
            boolean enabled,
            int authLimitPerMin,
            int bookingLimitPerMin,
            JsonMapper jsonMapper,
            Clock clock) {
        this.enabled = enabled;
        this.authLimitPerMin = authLimitPerMin;
        this.bookingLimitPerMin = bookingLimitPerMin;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!enabled || !"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        String bucketGroup = null;
        int limit = 0;
        if (isAuthWrite(path)) {
            bucketGroup = "auth";
            limit = authLimitPerMin;
        } else if ((ApiPaths.GUEST + "/bookings").equals(path)) {
            bucketGroup = "booking";
            limit = bookingLimitPerMin;
        }
        if (bucketGroup == null || limit <= 0) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = clock.millis();
        if (buckets.size() > MAX_BUCKETS) {
            buckets.entrySet().removeIf(e -> now - e.getValue().windowStartMs >= WINDOW_MS);
        }

        String key = bucketGroup + ":" + clientIp(request);
        WindowCounter counter =
                buckets.compute(
                        key,
                        (k, existing) -> {
                            if (existing == null || now - existing.windowStartMs >= WINDOW_MS) {
                                return new WindowCounter(now);
                            }
                            return existing;
                        });

        int count = counter.hits.incrementAndGet();
        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, limit - count)));

        if (count > limit) {
            long retryAfterSec = Math.max(1L, (WINDOW_MS - (now - counter.windowStartMs) + 999L) / 1000L);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(retryAfterSec));
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            jsonMapper.writeValue(
                    response.getOutputStream(),
                    ApiResponse.error(
                            HttpStatus.TOO_MANY_REQUESTS.value(),
                            "Quá nhiều yêu cầu, vui lòng thử lại sau ít phút."));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static boolean isAuthWrite(String path) {
        if (path == null) return false;
        return path.equals(ApiPaths.AUTH_GUEST + "/login")
                || path.equals(ApiPaths.AUTH_GUEST + "/register")
                || path.equals(ApiPaths.AUTH_PARTNER + "/login")
                || path.equals(ApiPaths.AUTH_ADMIN + "/login");
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            String first = (comma >= 0 ? forwarded.substring(0, comma) : forwarded).strip();
            if (!first.isEmpty()) return first;
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    private static final class WindowCounter {
        final long windowStartMs;
        final AtomicInteger hits = new AtomicInteger(0);

        WindowCounter(long windowStartMs) {
            this.windowStartMs = windowStartMs;
        }
    }
}
