package vn.staynest.feature.user;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.*;
import org.springframework.test.context.*;

import vn.staynest.feature.auth.AuthService;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=update",
            "spring.jpa.show-sql=false",
            "spring.sql.init.mode=never",
            "app.seed-data=false",
            "app.media.seed=false",
            "app.booking.expiry.enabled=false",
            "app.payment.refund.enabled=false"
        })
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BackendUpgradeMySqlIntegrationTest {
    @DynamicPropertySource
    static void legacy(DynamicPropertyRegistry r) throws Exception {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL"),
                password =
                        java.util.Objects.toString(
                                System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), "");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))
            throw new IllegalStateException("Unsafe upgrade fixture DB");
        try (var connection = java.sql.DriverManager.getConnection(url, "root", password);
                var sql = connection.createStatement()) {
            sql.execute(
                    "CREATE TABLE users(id BIGINT AUTO_INCREMENT PRIMARY KEY,email VARCHAR(255) NOT"
                        + " NULL UNIQUE,full_name VARCHAR(150) NOT NULL,password_hash VARCHAR(255)"
                        + " NOT NULL,role VARCHAR(20) NOT NULL,status VARCHAR(20) NOT"
                        + " NULL,created_at DATETIME(6) NOT NULL,updated_at DATETIME(6))"
                        + " ENGINE=InnoDB");
            sql.execute(
                    "INSERT INTO users(id,email,full_name,password_hash,role,status,created_at)"
                            + " VALUES(101,'legacy@example.test','Legacy"
                            + " User','unchanged-hash','GUEST','ACTIVE','2026-10-01 09:30:00')");
            sql.execute(
                    "CREATE TABLE refresh_tokens(id BIGINT AUTO_INCREMENT PRIMARY KEY,token_hash"
                        + " VARCHAR(64) NOT NULL UNIQUE,user_id BIGINT NOT NULL,expires_at"
                        + " DATETIME(6) NOT NULL,revoked BOOLEAN NOT NULL DEFAULT false,created_at"
                        + " DATETIME(6) NOT NULL) ENGINE=InnoDB");
            String hash =
                    java.util.HexFormat.of()
                            .formatHex(
                                    java.security.MessageDigest.getInstance("SHA-256")
                                            .digest(
                                                    "legacy-refresh"
                                                            .getBytes(
                                                                    java.nio.charset
                                                                            .StandardCharsets
                                                                            .UTF_8)));
            sql.execute(
                    "INSERT INTO refresh_tokens(token_hash,user_id,expires_at,revoked,created_at)"
                            + " VALUES('"
                            + hash
                            + "',101,'2099-01-01 00:00:00',false,'2026-10-01 09:30:00')");
            sql.execute(
                    "CREATE TABLE media_assets(id BIGINT AUTO_INCREMENT PRIMARY KEY,object_key"
                            + " VARCHAR(200) NOT NULL UNIQUE,content_type VARCHAR(60) NOT"
                            + " NULL,byte_size BIGINT NOT NULL,illustrative BOOLEAN NOT"
                            + " NULL,uploaded_by BIGINT NOT NULL,created_at DATETIME(6) NOT NULL)"
                            + " ENGINE=InnoDB");
            sql.execute(
                    "INSERT INTO"
                        + " media_assets(id,object_key,content_type,byte_size,illustrative,uploaded_by,created_at)"
                        + " VALUES(201,'images/legacy','image/jpeg',4,false,101,'2026-10-01"
                        + " 09:30:00')");
        }
        r.add("spring.datasource.url", () -> url);
        r.add("spring.datasource.username", () -> "root");
        r.add("spring.datasource.password", () -> password);
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired AuthService auth;

    @Test
    void upgradeKeepsLegacyUserAndImageAndAddsNullableColumnsAndDefaults() {
        assertEquals(
                "Legacy User",
                jdbc.queryForObject("SELECT full_name FROM users WHERE id=101", String.class));
        assertEquals(
                "unchanged-hash",
                jdbc.queryForObject("SELECT password_hash FROM users WHERE id=101", String.class));
        assertEquals(
                "images/legacy",
                jdbc.queryForObject(
                        "SELECT object_key FROM media_assets WHERE id=201", String.class));
        assertFalse(
                jdbc.queryForObject(
                        "SELECT deleting FROM media_assets WHERE id=201", Boolean.class));
        assertNull(
                jdbc.queryForObject("SELECT avatar_asset_id FROM users WHERE id=101", Long.class));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE"
                                + " CONSTRAINT_SCHEMA=DATABASE() AND"
                                + " CONSTRAINT_NAME='fk_users_avatar_asset'",
                        Integer.class));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE"
                                + " CONSTRAINT_SCHEMA=DATABASE() AND"
                                + " CONSTRAINT_NAME='fk_bookings_promotion'",
                        Integer.class));
    }

    @Test
    void legacyRefreshRequiresLoginWithoutDeletingUserOrHistory() {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", "legacy-refresh"));
        assertThrows(
                vn.staynest.exception.InvalidRefreshTokenException.class,
                () -> auth.refresh(request, new MockHttpServletResponse()));
        assertTrue(
                jdbc.queryForObject(
                        "SELECT revoked FROM refresh_tokens WHERE user_id=101", Boolean.class));
        assertEquals(
                1, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id=101", Integer.class));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM refresh_tokens WHERE user_id=101", Integer.class));
    }

    @Test
    void oldTimestampZoneMarkerDefaultsFalseWithoutRewritingRawDates() {
        assertFalse(
                jdbc.queryForObject(
                        "SELECT timestamps_utc FROM refresh_tokens WHERE user_id=101",
                        Boolean.class));
        assertEquals(
                "2099-01-01 00:00:00",
                jdbc.queryForObject(
                        "SELECT DATE_FORMAT(expires_at,'%Y-%m-%d %H:%i:%s') FROM refresh_tokens"
                            + " WHERE user_id=101",
                        String.class));
    }
}
