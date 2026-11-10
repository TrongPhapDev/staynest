package vn.staynest.feature.user;

import static org.junit.jupiter.api.Assertions.*;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.flyway.enabled=true",
            "spring.flyway.baseline-on-migrate=false",
            "spring.flyway.clean-disabled=true",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.show-sql=false",
            "app.seed-data=false",
            "app.media.seed=false",
            "app.booking.expiry.enabled=false"
        })
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class SchemaMigrationMySqlIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        String source = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (source == null || !source.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?") || source.contains(":3306/"))
            throw new IllegalStateException("Isolated schema migration only");
        String schema = "staynest_migration_" + java.util.UUID.randomUUID().toString().replace("-", "");
        String password = java.util.Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), "");
        try (var connection = java.sql.DriverManager.getConnection(source, "root", password);
                var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + schema);
        } catch (java.sql.SQLException failure) {
            throw new IllegalStateException("Cannot initialize isolated migration schema", failure);
        }
        r.add("spring.datasource.url", () -> source.replace("/staynest_inventory_it", "/" + schema));
        r.add("spring.datasource.username", () -> "root");
        r.add("spring.datasource.password", () -> password);
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    @Test
    void emptyDatabaseMigratesThenHibernateValidatesAndRerunIsNoOp() {
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "select count(*) from flyway_schema_history where success=1 and"
                            + " version='1'",
                        Long.class));
        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "select count(*) from information_schema.table_constraints where"
                            + " constraint_schema=database() and"
                            + " constraint_name='fk_bookings_confirmed_payment'",
                        Long.class));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "select count(*) from information_schema.statistics where"
                            + " table_schema=database() and table_name='payments' and"
                            + " index_name='uk_payments_active_booking'",
                        Long.class));
    }

    @Test
    void baselineDisabledPreventsSilentlyAdoptingUnknownNonemptyDatabase() {
        var dataSource = flyway.getConfiguration().getDataSource();
        long before = jdbc.queryForObject("select count(*) from users", Long.class);
        var untracked =
                Flyway.configure()
                        .dataSource(dataSource)
                        .table("refused_history")
                        .baselineOnMigrate(false)
                        .cleanDisabled(true)
                        .load();
        assertThrows(org.flywaydb.core.api.FlywayException.class, untracked::migrate);
        assertEquals(before, jdbc.queryForObject("select count(*) from users", Long.class));
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "select count(*) from information_schema.tables where"
                            + " table_schema=database() and table_name='refused_history'",
                        Long.class));
    }
}
