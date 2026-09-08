package vn.staynest.feature.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> { // Spring Data JPA tự sinh sẵn các method CRUD:
                                                                    // findById(), save(), delete(), findAll()... Không
                                                                    // cần viết SQL

    Optional<User> findByEmail(String email);
    // Spring Data tự dịch thành SELECT * FROM users WHERE email = ? — chỉ cần đặt
    // tên method đúng quy ước
    // Trả về Optional để tránh NullPointerException — phải gọi .orElseThrow() hoặc
    // .isPresent()

    boolean existsByEmail(String email);
    // Dịch thành SELECT COUNT(*) > 0 FROM users WHERE email = ? — dùng để check
    // trùng email khi register
}
