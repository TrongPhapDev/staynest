package vn.staynest.security;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import vn.staynest.feature.user.UserRepository;
import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Không tìm thấy tài khoản với email " + email));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail()) // username = email
                .password(user.getPasswordHash()) // password = passwordHash
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_" +
                                user.getRole().name()) // role = ROLE_ + role
                )) // ⑦ Spring Security yêu cầu authority có prefix "ROLE_"
                   // user.getRole() = UserRole.PARTNER
                   // → "ROLE_PARTNER"
                   // hasRole("PARTNER") ≡ hasAuthority("ROLE_PARTNER")
                .build();
    }
}
