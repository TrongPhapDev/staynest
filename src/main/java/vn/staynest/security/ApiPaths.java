package vn.staynest.security;

final class ApiPaths {
    static final String[] PUBLIC_AUTH = {
            "/api/v1/auth/register", "/api/v1/auth/login",
            "/api/v1/auth/refresh", "/api/v1/auth/logout"
    };
    static final String[] PROPERTY_OWNER_READ = {
            "/api/v1/properties/mine", "/api/v1/properties/mine/**"
    };
    static final String[] API_DOCUMENTATION = {
            "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"
    };

    private ApiPaths() {
    }
}
