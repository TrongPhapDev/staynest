package vn.staynest.feature.partner;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PartnerRepository extends JpaRepository<Partner, Long> {
    boolean existsByUserId(Long userId);

    Optional<Partner> findByUserId(Long userId);
}
