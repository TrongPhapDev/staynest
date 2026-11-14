package vn.staynest.security;

public final class ApiPaths {
    public static final String API = "/api/v1";
    public static final String PUBLIC = API + "/public";
    public static final String GUEST = API + "/guest";
    public static final String PARTNER = API + "/partner";
    public static final String ADMIN = API + "/admin";
    public static final String AUTH_GUEST = API + "/auth/guest";
    public static final String AUTH_PARTNER = API + "/auth/partner";
    public static final String AUTH_ADMIN = API + "/auth/admin";
    static final String[] ROLE_AUTH_POST = {
        AUTH_GUEST + "/register", AUTH_GUEST + "/login", AUTH_GUEST + "/refresh", AUTH_GUEST + "/logout",
        AUTH_PARTNER + "/login", AUTH_PARTNER + "/refresh", AUTH_PARTNER + "/logout",
        AUTH_ADMIN + "/login", AUTH_ADMIN + "/refresh", AUTH_ADMIN + "/logout"
    };
    static final String[] ROLE_AUTH_SESSION = {
        AUTH_GUEST + "/session", AUTH_PARTNER + "/session", AUTH_ADMIN + "/session"
    };
    static final String[] PUBLIC_AUTH = ROLE_AUTH_POST;
    public static final String MEDIA_BINARY = API + "/media/{id:[0-9]+}";
    public static final String VNPAY_IPN = API + "/payments/callback/vnpay";
    static final String[] PUBLIC_READ = {
        PUBLIC + "/properties", PUBLIC + "/properties/top", PUBLIC + "/properties/search", PUBLIC + "/properties/{id:[0-9]+}",
        PUBLIC + "/properties/{id:[0-9]+}/experience",
        PUBLIC + "/room-types", PUBLIC + "/room-types/{id:[0-9]+}",
        PUBLIC + "/rate-plans", PUBLIC + "/rate-plans/{id:[0-9]+}", PUBLIC + "/availability",
        PUBLIC + "/cancellation-policies", PUBLIC + "/cancellation-policies/{id:[0-9]+}",
        PUBLIC + "/reviews/property/{id:[0-9]+}", PUBLIC + "/site-content", PUBLIC + "/amenities"
    };
    static final String[] API_DOCUMENTATION = {
            "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"
    };

    private ApiPaths() {
    }
}
