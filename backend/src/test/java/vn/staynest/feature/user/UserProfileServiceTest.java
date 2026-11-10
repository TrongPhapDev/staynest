package vn.staynest.feature.user;

import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.user.dto.UpdateProfileRequest;
import vn.staynest.security.SecurityUtil;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {
    @Mock UserRepository users;
    @Mock SecurityUtil security;
    @Mock EntityManager em;
    @InjectMocks UserProfileService service;

    User actor(User.UserRole role) {
        var u=new User();u.setId(7L);u.setEmail("me@example.test");u.setFullName("Old Name");
        u.setPasswordHash("unchanged-password-hash");u.setRole(role);
        when(security.getCurrentUserEmail()).thenReturn(u.getEmail());
        when(users.findAuthLockedByEmail(u.getEmail())).thenReturn(Optional.of(u));return u;
    }

    @Test void updatesOwnNameForAllRolesWithoutChangingOtherFields() {
        for(var role:User.UserRole.values()) {
            var user=actor(role);
            var response=service.update(new UpdateProfileRequest("  Nguyễn Văn An  "));
            assertEquals(7L,response.id());assertEquals("Nguyễn Văn An",response.fullName());
            assertEquals("me@example.test",response.email());assertEquals(role.name(),response.role());
            assertEquals(User.UserStatus.ACTIVE,user.getStatus());
            assertEquals("unchanged-password-hash",user.getPasswordHash());
        }
        verify(users,times(3)).flush();
    }

    @Test void validatesNullShortLongAndControlCharactersBeforeDatabase() {
        assertThrows(InvalidRequestException.class,()->service.update(null));
        for(String name:Arrays.asList(null,"","  "," a ","x".repeat(151),"An\nNguyen","An\u0000Nguyen")) {
            assertThrows(InvalidRequestException.class,()->service.update(new UpdateProfileRequest(name)));
        }
        verifyNoInteractions(users,security,em);
    }

    @Test void missingAccountReturns403() {
        when(security.getCurrentUserEmail()).thenReturn("missing@example.test");
        when(users.findAuthLockedByEmail("missing@example.test")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class,()->service.update(new UpdateProfileRequest("Valid Name")));
        verify(users,never()).flush();
    }

    @Test void checksStatusAfterRealLockRefreshBoundary() {
        var user=actor(User.UserRole.GUEST);
        doAnswer(call->{user.setStatus(User.UserStatus.LOCKED);return null;})
                .when(em).refresh(user,LockModeType.PESSIMISTIC_WRITE);
        assertThrows(AccessDeniedException.class,()->service.update(new UpdateProfileRequest("New Name")));
        assertEquals("Old Name",user.getFullName());verify(users,never()).flush();
    }

    @Test void alreadyLockedUserCannotEdit() {
        var user=actor(User.UserRole.PARTNER);user.setStatus(User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class,()->service.update(new UpdateProfileRequest("New Name")));
        assertEquals("Old Name",user.getFullName());verify(users,never()).flush();
    }

    @Test void identicalNameIsIdempotent() {
        var user=actor(User.UserRole.ADMIN);
        var response=service.update(new UpdateProfileRequest("Old Name"));
        assertEquals(user.getFullName(),response.fullName());
        verify(users,never()).save(any(User.class));
    }
}
