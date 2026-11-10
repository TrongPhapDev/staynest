package vn.staynest.feature.auth;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import vn.staynest.feature.user.UserRepository;

@Service
public class RefreshTokenCleanup {
    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final EntityManager em;

    public RefreshTokenCleanup(
            RefreshTokenRepository tokens, UserRepository users, EntityManager em) {
        this.tokens = tokens;
        this.users = users;
        this.em = em;
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            timeout = 15)
    public void purge(Long id, java.time.Instant cutoff, java.time.ZoneId legacyZone) {
        var probe = tokens.findById(id).orElse(null);
        if (probe == null) return;
        var user = users.findById(probe.getUserId()).orElse(null);
        if (user != null) em.refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        var token = tokens.findLockedById(id).orElse(null);
        if (token == null) return;
        em.refresh(token, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (token.expiresAtInstant(legacyZone).isBefore(cutoff)) {
            tokens.delete(token);
            tokens.flush();
        }
    }
}
