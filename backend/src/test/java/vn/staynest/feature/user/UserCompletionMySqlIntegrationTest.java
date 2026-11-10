package vn.staynest.feature.user;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.feature.auth.*;
import vn.staynest.security.SecurityUtil;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.sql.init.mode=never",
            "app.seed-data=false",
            "app.media.seed=false",
            "app.booking.expiry.enabled=false",
            "app.payment.refund.enabled=false"
        })
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class UserCompletionMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry r) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))
            throw new IllegalStateException("Refusing non-isolated DB");
        r.add("spring.datasource.url", () -> url);
        r.add("spring.datasource.username", () -> "root");
        r.add(
                "spring.datasource.password",
                () -> Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Autowired UserProfileService service;
    @Autowired UserRepository users;
    @Autowired AuthService auth;
    @Autowired RefreshTokenRepository tokens;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean SecurityUtil security;
    TransactionTemplate tx;
    User actor, other;

    @BeforeEach
    void fixture() {
        tx = new TransactionTemplate(manager);
        jdbc.execute("DROP TRIGGER IF EXISTS profile_update_failure");
        tx.executeWithoutResult(
                state -> {
                    actor = create();
                    other = create();
                    var t = new RefreshToken();
                    t.setUserId(actor.getId());
                    t.setTokenHash(UUID.randomUUID().toString());
                    t.setExpiresAt(LocalDateTime.now().plusHours(1));
                    tokens.saveAndFlush(t);
                });
        when(security.getCurrentUserEmail()).thenReturn(actor.getEmail());
        authenticate();
    }

    @AfterEach
    void cleanup() {
        jdbc.execute("DROP TRIGGER IF EXISTS profile_update_failure");
        SecurityContextHolder.clearContext();
    }

    void authenticate() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                actor.getEmail(),
                                "unused",
                                List.of(new SimpleGrantedAuthority("ROLE_GUEST"))));
    }

    User create() {
        var u = new User();
        u.setEmail(UUID.randomUUID() + "@example.test");
        u.setFullName("Original Name");
        u.setPasswordHash("unchanged-hash");
        u.setRole(User.UserRole.GUEST);
        return users.saveAndFlush(u);
    }

    String name(long id) {
        return jdbc.queryForObject("SELECT full_name FROM users WHERE id=?", String.class, id);
    }

    @Autowired UserLifecycleService lifecycle;
    @Autowired UserAvatarService avatars;
    @Autowired vn.staynest.feature.catalog.MediaAssetRepository assets;
    @Autowired vn.staynest.feature.catalog.CatalogContentService content;
    @Autowired vn.staynest.feature.catalog.MediaCleanupService cleanup;

    vn.staynest.feature.catalog.MediaAsset image(Long owner) {
        return tx.execute(
                s ->
                        assets.saveAndFlush(
                                new vn.staynest.feature.catalog.MediaAsset(
                                        "images/" + UUID.randomUUID(),
                                        "image/jpeg",
                                        4,
                                        false,
                                        owner)));
    }

    void admin() {
        tx.executeWithoutResult(
                s -> users.findById(actor.getId()).orElseThrow().setRole(User.UserRole.ADMIN));
        actor.setRole(User.UserRole.ADMIN);
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                actor.getEmail(),
                                "unused",
                                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @Test
    void ownAvatarIsPersistedAndVisibleThroughAuthAndPublicImage() {
        var photo = image(actor.getId());
        var result = avatars.attach(photo.getId());
        assertEquals(photo.getUrl(), result.avatarUrl());
        assertEquals(photo.getUrl(), auth.getMe(actor.getEmail()).avatarUrl());
        assertEquals(photo.getId(), content.visibleAsset(photo.getId()).getId());
        avatars.attach(null);
        assertNull(auth.getMe(actor.getEmail()).avatarUrl());
    }

    @Test
    void cannotAttachAnotherUsersImage() {
        var photo = image(other.getId());
        assertThrows(
                vn.staynest.exception.ResourceNotFoundException.class,
                () -> avatars.attach(photo.getId()));
        assertNull(auth.getMe(actor.getEmail()).avatarUrl());
    }

    @Test
    void avatarUpdateRollbackPreservesOldPhoto() {
        var old = image(actor.getId());
        var next = image(actor.getId());
        avatars.attach(old.getId());
        jdbc.execute(
                "CREATE TRIGGER profile_update_failure BEFORE UPDATE ON users FOR EACH ROW SIGNAL"
                        + " SQLSTATE '45000' SET MESSAGE_TEXT='isolated avatar failure'");
        assertThrows(RuntimeException.class, () -> avatars.attach(next.getId()));
        assertEquals(old.getUrl(), auth.getMe(actor.getEmail()).avatarUrl());
    }

    @Test
    void roleChangeCommitsWithSessionRevocation() {
        admin();
        tx.executeWithoutResult(
                s -> {
                    var token = new RefreshToken();
                    token.setUserId(other.getId());
                    token.setTokenHash(UUID.randomUUID().toString());
                    token.setExpiresAt(LocalDateTime.now().plusHours(1));
                    tokens.saveAndFlush(token);
                });
        lifecycle.role(
                other.getId(),
                new vn.staynest.feature.user.dto.UpdateUserRoleRequest(User.UserRole.ADMIN));
        assertEquals(
                "ADMIN",
                jdbc.queryForObject(
                        "SELECT role FROM users WHERE id=?", String.class, other.getId()));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=false",
                        Integer.class,
                        other.getId()));
    }

    @Test
    void onlyUnreferencedLockedUserCanBeDeleted() {
        admin();
        assertThrows(
                vn.staynest.exception.ResourceConflictException.class,
                () -> lifecycle.delete(other.getId()));
        tx.executeWithoutResult(
                s -> users.findById(other.getId()).orElseThrow().setStatus(User.UserStatus.LOCKED));
        lifecycle.delete(other.getId());
        assertFalse(users.existsById(other.getId()));
        assertTrue(users.existsById(actor.getId()));
    }

    @Test
    void uploadedMediaBlocksUserDeletionWithoutRemovingData() {
        admin();
        var photo = image(other.getId());
        tx.executeWithoutResult(
                s -> users.findById(other.getId()).orElseThrow().setStatus(User.UserStatus.LOCKED));
        assertThrows(
                vn.staynest.exception.ResourceConflictException.class,
                () -> lifecycle.delete(other.getId()));
        assertTrue(users.existsById(other.getId()));
        assertTrue(assets.existsById(photo.getId()));
    }

    @Test
    void cleanupProtectsAvatarAndTombstonePreventsRacingAttach() {
        var photo = image(actor.getId());
        jdbc.update(
                "UPDATE media_assets SET created_at=? WHERE id=?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(172800)),
                photo.getId());
        avatars.attach(photo.getId());
        assertNull(cleanup.reserve(photo.getId(), 24));
        avatars.attach(null);
        assertEquals(photo.getObjectKey(), cleanup.reserve(photo.getId(), 24));
        assertThrows(
                vn.staynest.exception.ResourceNotFoundException.class,
                () -> avatars.attach(photo.getId()));
        cleanup.complete(photo.getId());
        assertFalse(assets.existsById(photo.getId()));
    }

    @Test
    void cleanupDoesNotDeleteFreshUpload() {
        var photo = image(actor.getId());
        assertNull(cleanup.reserve(photo.getId(), 24));
        cleanup.complete(photo.getId());
        assertTrue(assets.existsById(photo.getId()));
    }

    @Test
    void orphanWorkerSkipsLiveAvatarAndRetriesFailedStorageDelete() {
        var protectedImage = image(actor.getId());
        var orphan = image(other.getId());
        jdbc.update(
                "UPDATE media_assets SET created_at=? WHERE id IN (?,?)",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(172800)),
                protectedImage.getId(),
                orphan.getId());
        avatars.attach(protectedImage.getId());
        var storage = mock(vn.staynest.feature.catalog.ObjectStorage.class);
        doAnswer(
                        call -> {
                            assertFalse(
                                    org.springframework.transaction.support
                                            .TransactionSynchronizationManager
                                            .isActualTransactionActive());
                            throw new IllegalStateException("storage timeout");
                        })
                .when(storage)
                .delete(orphan.getObjectKey());
        var worker =
                new vn.staynest.feature.catalog.MediaCleanupWorker(
                        assets, cleanup, storage, java.time.Clock.systemUTC(), 24, 20);
        worker.run();
        assertTrue(assets.findById(orphan.getId()).orElseThrow().isDeleting());
        assertTrue(assets.existsById(protectedImage.getId()));
        doNothing().when(storage).delete(orphan.getObjectKey());
        worker.run();
        assertFalse(assets.existsById(orphan.getId()));
        assertTrue(assets.existsById(protectedImage.getId()));
        verify(storage, never()).delete(protectedImage.getObjectKey());
    }

    @Test
    void avatarNamedForeignKeyExistsInRealSchema() {
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE"
                            + " CONSTRAINT_SCHEMA=DATABASE() AND"
                            + " CONSTRAINT_NAME='fk_users_avatar_asset' AND TABLE_NAME='users' AND"
                            + " COLUMN_NAME='avatar_asset_id' AND"
                            + " REFERENCED_TABLE_NAME='media_assets'",
                        Integer.class));
    }
    @org.springframework.test.context.bean.override.mockito.MockitoBean vn.staynest.feature.catalog.ObjectStorage objectStorage;
    @Autowired vn.staynest.feature.catalog.MediaUploadService uploads;
    @Test void lockDuringS3UploadRejectsMetadataAndCompensatesNewObject(){
        long before=assets.count();
        doAnswer(call->{assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());tx.executeWithoutResult(state->users.findById(actor.getId()).orElseThrow().setStatus(User.UserStatus.LOCKED));return null;}).when(objectStorage).put(anyString(),any(),anyString());
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->uploads.uploadAvatar(new byte[]{(byte)255,(byte)216,(byte)255,0}));
        assertEquals(before,assets.count());var key=org.mockito.ArgumentCaptor.forClass(String.class);verify(objectStorage).put(key.capture(),any(),eq("image/jpeg"));verify(objectStorage).delete(key.getValue());
    }
}
