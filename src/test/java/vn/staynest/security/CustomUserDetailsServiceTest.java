package vn.staynest.security;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import vn.staynest.feature.user.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomUserDetailsServiceTest {
    @Test
    void activeUserHasCurrentRoleAndUnlockedAccount() {
        var users = mock(UserRepository.class);
        var user = new User();
        user.setEmail("auth@example.com");
        user.setPasswordHash("encoded-password");
        user.setRole(User.UserRole.PARTNER);
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        var result = new CustomUserDetailsService(users).loadUserByUsername(user.getEmail());
        assertTrue(result.isAccountNonLocked());
        assertEquals("encoded-password", result.getPassword());
        assertTrue(result.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_PARTNER")));
    }

    @Test
    void lockedOrMissingStatusCannotAuthenticate() {
        var users = mock(UserRepository.class);
        var user = new User();
        user.setEmail("auth@example.com");
        user.setPasswordHash("encoded-password");
        user.setRole(User.UserRole.GUEST);
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        var service = new CustomUserDetailsService(users);
        user.setStatus(User.UserStatus.LOCKED);
        assertFalse(service.loadUserByUsername(user.getEmail()).isAccountNonLocked());
        user.setStatus(null);
        assertFalse(service.loadUserByUsername(user.getEmail()).isAccountNonLocked());
    }

    @Test
    void missingUserIsAnAuthenticationLookupFailure() {
        var users = mock(UserRepository.class);
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        assertThrows(UsernameNotFoundException.class,
                () -> new CustomUserDetailsService(users).loadUserByUsername("missing@example.com"));
    }
}
