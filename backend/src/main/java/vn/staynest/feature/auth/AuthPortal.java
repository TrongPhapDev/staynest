package vn.staynest.feature.auth;

import vn.staynest.feature.user.User;

public enum AuthPortal {
    GUEST(User.UserRole.GUEST), PARTNER(User.UserRole.PARTNER), ADMIN(User.UserRole.ADMIN);

    private final User.UserRole role;
    AuthPortal(User.UserRole role) { this.role = role; }
    public User.UserRole role() { return role; }
    public String accessCookie() { return name().toLowerCase(java.util.Locale.ROOT) + "_token"; }
    public String refreshCookie() { return name().toLowerCase(java.util.Locale.ROOT) + "_refresh_token"; }
    public String familyPrefix() { return name() + ":"; }
}
