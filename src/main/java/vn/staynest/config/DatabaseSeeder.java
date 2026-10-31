package vn.staynest.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;

@Component
@Profile({ "dev", "test" })
public class DatabaseSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DatabaseSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            System.out.println(">>> [DatabaseSeeder] DB đã có data, bỏ qua seed");
            return;

        }
        seedUsers();
        System.out.println(">>> [DatabaseSeeder] Seed xong 3 user mẫu");
    }

    private void seedUsers() {
                         
        String hashedPassword = passwordEncoder.encode("Password123!");

        var guest = new User();
        guest.setEmail("guest@staynest.vn");
        guest.setFullName("Nguyen Van Guest");
        guest.setPasswordHash(hashedPassword);
        guest.setRole(User.UserRole.GUEST);

        var partner = new User();
        partner.setEmail("partner@staynest.vn");
        partner.setFullName("Tran Thi Partner");
        partner.setPasswordHash(hashedPassword);
        partner.setRole(User.UserRole.PARTNER);

        var admin = new User();
        admin.setEmail("admin@staynest.vn");
        admin.setFullName("Admin StayNest");
        admin.setPasswordHash(hashedPassword);
        admin.setRole(User.UserRole.ADMIN);

                                 
        userRepository.saveAll(java.util.List.of(guest, partner, admin));
    }

}
