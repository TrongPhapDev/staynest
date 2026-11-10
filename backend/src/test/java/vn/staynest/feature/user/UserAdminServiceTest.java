package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.*;
import vn.staynest.feature.auth.*;
import vn.staynest.feature.user.dto.*;
import vn.staynest.security.SecurityUtil;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock SecurityUtil security;
    @Mock EntityManager em;
    @InjectMocks UserAdminService service;

    User user(long id, User.UserRole role) {
        var u = new User(); u.setId(id); u.setEmail("u" + id + "@example.test");
        u.setFullName("User " + id); u.setRole(role); u.setPasswordHash("never-return"); return u;
    }

    User admin() {
        var admin = user(10, User.UserRole.ADMIN);
        when(security.getCurrentUserEmail()).thenReturn(admin.getEmail());
        when(users.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        return admin;
    }

    @Test void lockRevokesAllActiveTokensWithoutChangingRole() {
        var admin = admin(); var target = user(2, User.UserRole.PARTNER);
        when(users.findById(2L)).thenReturn(Optional.of(target));
        when(users.findById(10L)).thenReturn(Optional.of(admin));
        var a = new RefreshToken(); var b = new RefreshToken();
        when(tokens.findAllByUserIdAndRevokedFalseOrderByIdAsc(2L)).thenReturn(List.of(a,b));
        var result = service.updateStatus(2L, new UpdateUserStatusRequest(User.UserStatus.LOCKED));
        assertEquals(User.UserStatus.LOCKED, result.status()); assertEquals(User.UserRole.PARTNER, result.role());
        assertTrue(a.getRevoked()); assertTrue(b.getRevoked());
        var order = inOrder(users, tokens);
        order.verify(users).findById(2L); order.verify(users).findById(10L);
        order.verify(tokens).findAllByUserIdAndRevokedFalseOrderByIdAsc(2L);
        order.verify(users).flush();
    }

    @Test void unlockDoesNotRestoreRevokedTokens() {
        var admin = admin(); var target = user(20, User.UserRole.GUEST); target.setStatus(User.UserStatus.LOCKED);
        when(users.findById(10L)).thenReturn(Optional.of(admin));
        when(users.findById(20L)).thenReturn(Optional.of(target));
        assertEquals(User.UserStatus.ACTIVE, service.updateStatus(20L,
                new UpdateUserStatusRequest(User.UserStatus.ACTIVE)).status());
        verifyNoInteractions(tokens);
    }

    @Test void cannotLockOwnAdminAccount() {
        var admin = admin(); when(users.findById(10L)).thenReturn(Optional.of(admin));
        assertThrows(ResourceConflictException.class, () -> service.updateStatus(10L,
                new UpdateUserStatusRequest(User.UserStatus.LOCKED)));
        assertEquals(User.UserStatus.ACTIVE, admin.getStatus()); verifyNoInteractions(tokens);
    }

    @Test void rechecksActorAfterLockWait() {
        var admin = admin(); var target = user(20, User.UserRole.GUEST);
        when(users.findById(10L)).thenReturn(Optional.of(admin));
        when(users.findById(20L)).thenReturn(Optional.of(target));
        doAnswer(call -> { admin.setStatus(User.UserStatus.LOCKED); return null; }).when(em)
                .refresh(eq(admin), eq(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
        assertThrows(AccessDeniedException.class, () -> service.updateStatus(20L,
                new UpdateUserStatusRequest(User.UserStatus.LOCKED)));
        assertEquals(User.UserStatus.ACTIVE, target.getStatus()); verifyNoInteractions(tokens);
    }

    @Test void staleAdminClaimIsDeniedBeforeTargetRead() {
        var actor = admin(); actor.setRole(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class, () -> service.detail(20L));
        verify(users, never()).findSnapshotById(anyLong());
    }

    @Test void missingTargetReturns404() {
        admin(); when(users.findSnapshotById(20L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.detail(20L));
    }

    @Test void boundedListUsesStableSortAndReturnsMetadata() {
        admin(); var target = user(20, User.UserRole.GUEST);
        when(users.findAll(ArgumentMatchers.<Specification<User>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(target), PageRequest.of(0,10), 1));
        var result = service.list(0,10,User.UserRole.GUEST,User.UserStatus.ACTIVE);
        assertEquals(1, result.meta().totalElements()); assertEquals(20L, result.content().getFirst().id());
        verify(users).findAll(ArgumentMatchers.<Specification<User>>any(),
                eq(PageRequest.of(0,10,Sort.by("id").ascending())));
    }

    @Test void rejectsUnboundedAndOverflowPagination() {
        admin();
        for (int[] args : List.of(new int[]{-1,10},new int[]{0,0},new int[]{0,51},new int[]{Integer.MAX_VALUE,50})) {
            assertThrows(InvalidRequestException.class, () -> service.list(args[0],args[1],null,null));
        }
        verify(users, never()).findAll(ArgumentMatchers.<Specification<User>>any(), any(Pageable.class));
    }
}
