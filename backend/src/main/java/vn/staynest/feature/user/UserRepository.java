package vn.staynest.feature.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findAuthLockedByEmail(String email);

    Optional<User> findSnapshotById(Long id);

    boolean existsByAvatar_IdAndStatus(Long assetId,User.UserStatus status);

    boolean existsByAvatar_Id(Long assetId);

    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<User> findBookingActorByEmail(String email);
}
