package vn.staynest.feature.cancellationpolicy;

import jakarta.persistence.LockModeType;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.PartTree;
import static org.junit.jupiter.api.Assertions.*;

class CancellationPolicyMappingTest {
    @Test
    void offlineSchemaHasDecimalPercentageAndRequiredFields() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            var metadata = new MetadataSources(registry).addAnnotatedClass(CancellationPolicy.class).buildMetadata();
            var table = metadata.getEntityBinding(CancellationPolicy.class.getName()).getTable();
            assertEquals("cancellation_policies", table.getName());
            var columns = table.getColumns().stream()
                    .collect(java.util.stream.Collectors.toMap(c -> c.getName(), c -> c));
            assertEquals("decimal(5,2)", columns.get("penalty_percent").getSqlType(metadata));
            for (String name : java.util.List.of("name", "free_cancel_before_hours", "penalty_percent", "status",
                    "created_at")) {
                assertFalse(columns.get(name).isNullable());
            }
            assertEquals("varchar(150)", columns.get("name").getSqlType(metadata));
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void derivedPathsAndLockAnnotationAreValid() throws Exception {
        assertEquals("id", new PartTree("findLockedById", CancellationPolicy.class).getParts().iterator().next()
                .getProperty().toDotPath());
        assertEquals(2, new PartTree("findByIdAndStatus", CancellationPolicy.class).getParts().stream().count());
        assertEquals("status", new PartTree("findAllByStatus", CancellationPolicy.class).getParts().iterator().next()
                .getProperty().toDotPath());
        assertEquals(LockModeType.PESSIMISTIC_WRITE,
                CancellationPolicyRepository.class.getMethod("findLockedById", Long.class)
                        .getAnnotation(org.springframework.data.jpa.repository.Lock.class).value());
    }
}
