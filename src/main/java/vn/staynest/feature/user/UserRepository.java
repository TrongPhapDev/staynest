package vn.staynest.feature.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

@Repository
public interface UserRepository extends JpaRepository<User, Long> { // Spring Data JPA tự sinh sẵn các method CRUD:
                                                                    // findById(), save(), delete(), findAll()... Không
                                                                    // cần viết SQL

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
    // Dịch thành SELECT COUNT(*) > 0 FROM users WHERE email = ? — dùng để check
    // trùng email khi register

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);
}
