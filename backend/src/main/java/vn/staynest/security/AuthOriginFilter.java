package vn.staynest.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

import tools.jackson.databind.json.JsonMapper;

import vn.staynest.dto.ApiResponse;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Set;

final class AuthOriginFilter extends OncePerRequestFilter {
    private final Set<String> origins;
    private final JsonMapper json;

    AuthOriginFilter(Set<String> origins, JsonMapper json) {
        this.origins = Set.copyOf(origins);
        this.json = json;
    }

    static String origin(String value, boolean allowPath) {
        try {
            var uri = URI.create(value);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    || uri.getHost() == null
                    || uri.getRawUserInfo() != null
                    || uri.getRawFragment() != null
                    || (!allowPath
                            && ((uri.getRawPath() != null && !uri.getRawPath().isEmpty())
                                    || uri.getRawQuery() != null))) {
                return null;
            }
            int port = uri.getPort();
            if (port == 80 && uri.getScheme().equals("http")
                    || port == 443 && uri.getScheme().equals("https")) port = -1;
            return new URI(
                            uri.getScheme(),
                            null,
                            uri.getHost().toLowerCase(java.util.Locale.ROOT),
                            port,
                            null,
                            null,
                            null)
                    .toString();
        } catch (Exception ex) {
            return null;
        }
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String path = request.getServletPath();
        if (path.isEmpty())
            path = request.getRequestURI().substring(request.getContextPath().length());
        if (!"POST".equals(request.getMethod()) || !Set.of(ApiPaths.PUBLIC_AUTH).contains(path)) {
            chain.doFilter(request, response);
            return;
        }
        String supplied = request.getHeader("Origin");
        String referer = request.getHeader("Referer");
        boolean cookie =
                request.getCookies() != null
                        && Arrays.stream(request.getCookies())
                                .anyMatch(c -> "refresh_token".equals(c.getName())
                                        || Arrays.stream(vn.staynest.feature.auth.AuthPortal.values())
                                                .anyMatch(portal -> portal.refreshCookie().equals(c.getName())
                                                        || portal.accessCookie().equals(c.getName())));
        boolean needsSource = cookie || request.getHeader("Sec-Fetch-Site") != null;
        String source =
                supplied != null
                        ? origin(supplied, false)
                        : referer != null ? origin(referer, true) : null;
        if ((supplied != null || referer != null || needsSource)
                && (source == null || !origins.contains(source))) {
            response.setStatus(403);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Cache-Control", "no-store");
            json.writeValue(
                    response.getOutputStream(),
                    ApiResponse.error(403, "Nguồn yêu cầu không hợp lệ"));
            return;
        }
        chain.doFilter(request, response);
    }
}
