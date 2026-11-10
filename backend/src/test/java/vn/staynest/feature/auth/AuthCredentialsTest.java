package vn.staynest.feature.auth;

import jakarta.persistence.EntityManager;
import jakarta.validation.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.staynest.exception.*;
import vn.staynest.feature.auth.dto.*;
import vn.staynest.feature.user.*;
import vn.staynest.security.JwtConfig;
import java.sql.SQLException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthCredentialsTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock PasswordEncoder passwords;
    @Mock AuthenticationManager manager;
    @Mock JwtEncoder encoder;
    @Mock JwtConfig config;
    @Mock EntityManager em;
    ValidatorFactory factory;
    AuthService service;
    @BeforeEach void setup(){factory=Validation.buildDefaultValidatorFactory();
        service=new AuthService(users,tokens,passwords,manager,encoder,config,em,factory.getValidator(),false,mock(org.springframework.transaction.PlatformTransactionManager.class),java.time.Clock.systemUTC(),"");}
    @AfterEach void cleanup(){factory.close();}
    RegisterRequest input(){return new RegisterRequest("  New Guest  ","  NEW@Example.Test  ","TestPass123!");}

    @Test void registerCreatesOnlyGuestActiveWithCanonicalEmailAndHash() {
        when(passwords.encode("TestPass123!")).thenReturn("bcrypt-hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(call->{User u=call.getArgument(0);u.setId(7L);return u;});
        var result=service.register(input());assertEquals("new@example.test",result.email());assertEquals("New Guest",result.fullName());
        assertEquals("GUEST",result.role());var saved=ArgumentCaptor.forClass(User.class);verify(users).saveAndFlush(saved.capture());
        assertEquals("bcrypt-hash",saved.getValue().getPasswordHash());assertEquals(User.UserStatus.ACTIVE,saved.getValue().getStatus());
        verifyNoInteractions(tokens,manager,encoder);
    }

    @Test void validatesRegistrationBeforeRepositoryOrHashing() {
        assertThrows(InvalidRequestException.class,()->service.register(null));
        for(var r:List.of(new RegisterRequest("A","a@b.test","TestPass123!"),
            new RegisterRequest("Good Name","bad","TestPass123!"),new RegisterRequest("Good Name","a@b.test","short"),
            new RegisterRequest("Good Name","a@b.test","é".repeat(37)),new RegisterRequest("Bad\nName","a@b.test","TestPass123!")))
            assertThrows(InvalidRequestException.class,()->service.register(r));
        verifyNoInteractions(users,passwords,manager,tokens);
    }

    @Test void preexistingEmailReturns409WithoutEchoingInputOrHashingPassword() {
        when(users.existsByEmail("new@example.test")).thenReturn(true);
        var error=assertThrows(DuplicateResourceException.class,()->service.register(input()));
        assertFalse(error.getMessage().contains("new@example.test"));verifyNoInteractions(passwords,tokens);
    }

    @Test void concurrentDuplicate1062Maps409AfterFlush() {
        when(passwords.encode(anyString())).thenReturn("hash");
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("unique",new SQLException("duplicate","23000",1062)));
        assertThrows(DuplicateResourceException.class,()->service.register(input()));
    }

    @Test void nonDuplicateDatabaseErrorIsNotMaskedAsEmailConflict() {
        when(passwords.encode(anyString())).thenReturn("hash");
        var failure=new DataIntegrityViolationException("check",new SQLException("check","HY000",3819));
        when(users.saveAndFlush(any(User.class))).thenThrow(failure);
        assertSame(failure,assertThrows(DataIntegrityViolationException.class,()->service.register(input())));
    }

    @Test void loginCanonicalizesEmailButPreservesPasswordSentToProvider() {
        String raw=" TestPass123! ";doThrow(new BadCredentialsException("wrong")).when(manager).authenticate(any());
        assertThrows(BadCredentialsException.class,()->service.login(new LoginRequest("  NEW@Example.Test  ",raw),new MockHttpServletResponse()));
        var token=ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);verify(manager).authenticate(token.capture());
        assertEquals("new@example.test",token.getValue().getName());assertEquals(raw,token.getValue().getCredentials());
        verifyNoInteractions(users,tokens);
    }

    @Test void malformedOrOver72ByteLoginNeverCallsProvider() {
        assertThrows(InvalidRequestException.class,()->service.login(null,new MockHttpServletResponse()));
        for(var r:List.of(new LoginRequest("bad","password"),new LoginRequest("a@b.test","é".repeat(37)),new LoginRequest("a@b.test"," ")))
            assertThrows(InvalidRequestException.class,()->service.login(r,new MockHttpServletResponse()));
        verifyNoInteractions(manager,users,tokens);
    }

    @Test void legacyShortPasswordCanReachProviderButCannotBeRegistered() {
        doThrow(new BadCredentialsException("wrong")).when(manager).authenticate(any());
        assertThrows(BadCredentialsException.class,()->service.login(new LoginRequest("a@b.test","abc"),new MockHttpServletResponse()));
        assertThrows(InvalidRequestException.class,()->service.register(new RegisterRequest("New Guest","a@b.test","abc")));
        verifyNoInteractions(users,tokens);
    }
}
