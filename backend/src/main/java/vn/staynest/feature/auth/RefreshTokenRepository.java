package vn.staynest.feature.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    java.util.List<RefreshToken> findByExpiresAtBeforeOrderByIdAsc(java.time.LocalDateTime cutoff,org.springframework.data.domain.Pageable page);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findLockedById(Long id);

    void deleteAllByUserId(Long userId);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findLockedByTokenHash(String tokenHash);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.List<RefreshToken> findAllByUserIdAndRevokedFalseOrderByIdAsc(Long userId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.List<RefreshToken> findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(Long userId, String familyId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.List<RefreshToken> findAllByUserIdAndFamilyIdIsNullAndRevokedFalseOrderByIdAsc(Long userId);


}
