package vn.staynest.feature.user;

import jakarta.persistence.*;
import jakarta.validation.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.staynest.exception.*;
import vn.staynest.feature.auth.RefreshTokenRepository;
import vn.staynest.feature.user.dto.CreateUserRequest;
import vn.staynest.security.SecurityUtil;
import java.sql.SQLException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class UserAdminCreateTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock SecurityUtil security;
    @Mock EntityManager em;
    @Mock PasswordEncoder passwords;
    ValidatorFactory factory;
    Validator validator;
    UserAdminService service;
    @BeforeEach void setup(){factory=Validation.buildDefaultValidatorFactory();validator=factory.getValidator();
        service=new UserAdminService(users,tokens,security,em,passwords,validator);}
    @AfterEach void cleanup(){factory.close();}
    User admin() {
        var u=new User();u.setId(1L);u.setEmail("admin@example.test");u.setRole(User.UserRole.ADMIN);
        when(security.getCurrentUserEmail()).thenReturn(u.getEmail());
        when(users.findByEmail(u.getEmail())).thenReturn(Optional.of(u));return u;
    }
    CreateUserRequest input(User.UserRole role){return new CreateUserRequest("  NEW@Example.Test  ","  New User  ","TestPass123!",role);}
    void locked(User a){when(users.findById(1L)).thenReturn(Optional.of(a));}

    @Test void normalizesAndCreatesActiveGuestWithoutIssuingTokens() {
        var a=admin();locked(a);when(passwords.encode("TestPass123!")).thenReturn("bcrypt-hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(call->{User u=call.getArgument(0);u.setId(7L);return u;});
        var result=service.create(input(null));
        assertEquals("new@example.test",result.email());assertEquals("New User",result.fullName());
        assertEquals(User.UserRole.GUEST,result.role());assertEquals(User.UserStatus.ACTIVE,result.status());
        var saved=ArgumentCaptor.forClass(User.class);verify(users).saveAndFlush(saved.capture());
        assertEquals("bcrypt-hash",saved.getValue().getPasswordHash());verifyNoInteractions(tokens);
        var order=inOrder(passwords,users);order.verify(users).findByEmail(a.getEmail());
        order.verify(passwords).encode("TestPass123!");order.verify(users).findById(1L);
    }

    @Test void adminMayExplicitlyCreateAdmin() {
        var a=admin();locked(a);when(passwords.encode(anyString())).thenReturn("hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(call->call.getArgument(0));
        assertEquals(User.UserRole.ADMIN,service.create(input(User.UserRole.ADMIN)).role());
    }

    @Test void partnerMustUseExistingPartnerWorkflow() {
        assertThrows(InvalidRequestException.class,()->service.create(input(User.UserRole.PARTNER)));
        verifyNoInteractions(users,passwords,security);
    }

    @Test void validatesUtf8BytesAndControlCharactersBeforeAnyDatabaseAccess() {
        for(var request:List.of(new CreateUserRequest("bad","Good Name","TestPass123!",null),
                new CreateUserRequest("a@b.test","A","TestPass123!",null),
                new CreateUserRequest("a@b.test","Good Name","é".repeat(37),null),
                new CreateUserRequest("a@b.test","Good Name","short",null),
                new CreateUserRequest("a@b.test","Bad\nName","TestPass123!",null))) {
            assertThrows(InvalidRequestException.class,()->service.create(request));
        }
        assertThrows(InvalidRequestException.class,()->service.create(null));
        verifyNoInteractions(users,passwords,security);
    }

    @Test void bcryptLimitAllowsExactly72Utf8BytesAndDoesNotStripPassword() {
        String raw="é".repeat(35)+"  ";assertEquals(72,raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        assertTrue(validator.validate(new CreateUserRequest("a@b.test","Good Name",raw,null)).isEmpty());
        assertFalse(validator.validate(new CreateUserRequest("a@b.test","Good Name",raw+"x",null)).isEmpty());
        assertEquals(raw,new CreateUserRequest("a@b.test","Good Name",raw,null).password());
    }

    @Test void staleAdminIsDeniedWithoutHashingPassword() {
        var a=admin();a.setRole(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class,()->service.create(input(null)));
        verifyNoInteractions(passwords);verify(users,never()).saveAndFlush(any(User.class));
    }

    @Test void checksAdminAgainAfterLockWait() {
        var a=admin();locked(a);when(passwords.encode(anyString())).thenReturn("hash");
        doAnswer(call->{a.setStatus(User.UserStatus.LOCKED);return null;}).when(em).refresh(a,LockModeType.PESSIMISTIC_WRITE);
        assertThrows(AccessDeniedException.class,()->service.create(input(null)));
        verify(users,never()).saveAndFlush(any(User.class));
    }

    @Test void existingEmailReturns409WithoutInsert() {
        var a=admin();locked(a);when(passwords.encode(anyString())).thenReturn("hash");
        when(users.existsByEmail("new@example.test")).thenReturn(true);
        assertThrows(DuplicateResourceException.class,()->service.create(input(null)));
        verify(users,never()).saveAndFlush(any(User.class));
    }

    @Test void onlyDuplicateKeyViolationIsMappedToEmailConflict() {
        var a=admin();locked(a);when(passwords.encode(anyString())).thenReturn("hash");
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("unique",new SQLException("duplicate","23000",1062)));
        assertThrows(DuplicateResourceException.class,()->service.create(input(null)));
        reset(users);when(users.findByEmail(a.getEmail())).thenReturn(Optional.of(a));locked(a);
        var other=new DataIntegrityViolationException("check",new SQLException("check","HY000",3819));
        when(users.saveAndFlush(any(User.class))).thenThrow(other);
        assertSame(other,assertThrows(DataIntegrityViolationException.class,()->service.create(input(null))));
    }
}
