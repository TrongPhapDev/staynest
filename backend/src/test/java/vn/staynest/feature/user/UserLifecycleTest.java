package vn.staynest.feature.user;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.staynest.exception.*;
import vn.staynest.feature.auth.*;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.catalog.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.user.dto.*;
import vn.staynest.security.SecurityUtil;

import java.util.*;

@ExtendWith(MockitoExtension.class)
class UserLifecycleTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock PartnerRepository partners;
    @Mock MediaAssetRepository media;
    @Mock BookingRepository bookings;
    @Mock SecurityUtil security;
    @Mock EntityManager em;
    UserLifecycleService service;
    User admin, target;

    @BeforeEach
    void setup() {
        service = new UserLifecycleService(users, tokens, partners, media, bookings, security, em);
        admin = user(1L, User.UserRole.ADMIN);
        target = user(2L, User.UserRole.GUEST);
        lenient().when(security.getCurrentUserEmail()).thenReturn("admin@test.com");
        lenient().when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(admin));
        lenient().when(users.findById(1L)).thenReturn(Optional.of(admin));
        lenient().when(users.findById(2L)).thenReturn(Optional.of(target));
    }

    User user(Long id, User.UserRole role) {
        var u = new User();
        u.setId(id);
        u.setRole(role);
        return u;
    }

    @Test
    void roleChangeRevokesAllActiveSessions() {
        var token = new RefreshToken();
        when(tokens.findAllByUserIdAndRevokedFalseOrderByIdAsc(2L)).thenReturn(List.of(token));
        service.role(2L, new UpdateUserRoleRequest(User.UserRole.ADMIN));
        assertEquals(User.UserRole.ADMIN, target.getRole());
        assertTrue(token.getRevoked());
    }

    @Test
    void sameRoleDoesNotRevokeSessions() {
        service.role(2L, new UpdateUserRoleRequest(User.UserRole.GUEST));
        verifyNoInteractions(tokens);
    }

    @Test
    void cannotSelfDemoteOrDelete() {
        assertThrows(
                ResourceConflictException.class,
                () -> service.role(1L, new UpdateUserRoleRequest(User.UserRole.GUEST)));
        assertThrows(ResourceConflictException.class, () -> service.delete(1L));
    }

    @Test
    void cannotAssignPartnerOutsidePartnerWorkflow() {
        assertThrows(
                ResourceConflictException.class,
                () -> service.role(2L, new UpdateUserRoleRequest(User.UserRole.PARTNER)));
        assertEquals(User.UserRole.GUEST, target.getRole());
    }

    @Test
    void activeUserCannotBeDeleted() {
        assertThrows(ResourceConflictException.class, () -> service.delete(2L));
        verify(users, never()).delete(target);
    }

    @Test
    void referencedUserCannotBeDeleted() {
        target.setStatus(User.UserStatus.LOCKED);
        when(media.existsByUploadedBy(2L)).thenReturn(true);
        assertThrows(ResourceConflictException.class, () -> service.delete(2L));
        verifyNoInteractions(tokens);
    }

    @Test
    void deletionRemovesTokensBeforeUser() {
        target.setStatus(User.UserStatus.LOCKED);
        service.delete(2L);
        var order = inOrder(tokens, users);
        order.verify(tokens).deleteAllByUserId(2L);
        order.verify(users).delete(target);
    }

    @Test
    void staleAdminClaimCannotManageUsers() {
        admin.setRole(User.UserRole.GUEST);
        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> service.role(2L, new UpdateUserRoleRequest(User.UserRole.ADMIN)));
    }
}
