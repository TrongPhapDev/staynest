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
                .withUsername(user.getEmail())                    
                .password(user.getPasswordHash())                           
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_" +
                                user.getRole().name())                       
                ))                                                         
                                                       
                                      
                                                                       
                .accountLocked(user.getStatus() != vn.staynest.feature.user.User.UserStatus.ACTIVE)
                .build();
    }
}
