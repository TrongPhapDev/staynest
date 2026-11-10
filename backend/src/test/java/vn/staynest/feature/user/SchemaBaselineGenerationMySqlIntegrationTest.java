package vn.staynest.feature.user;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create",
            "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target=target/schema-baseline-generated.sql",
            "spring.jpa.properties.hibernate.hbm2ddl.schema-generation.script.append=false",
            "spring.jpa.properties.jakarta.persistence.schema-generation.database.action=create",
            "app.seed-data=false",
            "app.media.seed=false",
            "app.booking.expiry.enabled=false",
            "spring.flyway.enabled=false"
        })
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class SchemaBaselineGenerationMySqlIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))
            throw new IllegalStateException("Isolated schema generation only");
        r.add("spring.datasource.url", () -> url);
        r.add("spring.datasource.username", () -> "root");
        r.add(
                "spring.datasource.password",
                () ->
                        java.util.Objects.toString(
                                System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Test
    void exportsFullMappedSchemaForReview() throws Exception {
        String ddl =
                java.nio.file.Files.readString(
                        java.nio.file.Path.of("target/schema-baseline-generated.sql"));
        assertTrue(ddl.contains("create table bookings"));
        assertTrue(ddl.contains("fk_bookings_confirmed_payment"));
        assertTrue(ddl.contains("uk_payments_active_booking"));
    }
}
