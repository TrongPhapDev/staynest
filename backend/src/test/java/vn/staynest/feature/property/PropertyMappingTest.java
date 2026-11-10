package vn.staynest.feature.property;

import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.CascadeType;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.Part;
import org.springframework.data.repository.query.parser.PartTree;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.user.User;
import static org.junit.jupiter.api.Assertions.*;

                                                                                        
class PropertyMappingTest {
    @Test
    void ormMetadataHasMandatoryNonUniquePartnerFkAndCatalogIndex() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .build();
        try {
            var metadata = new MetadataSources(registry)
                    .addAnnotatedClass(Property.class)
                    .addAnnotatedClass(Partner.class)
                    .addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.roomtype.RoomType.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class)
                    .buildMetadata();
            var table = metadata.getEntityBinding(Property.class.getName()).getTable();
            assertEquals("properties", table.getName());
            var fk = table.getForeignKeys().values().stream()
                    .filter(key -> "fk_properties_partner".equals(key.getName()))
                    .findFirst().orElseThrow();
            assertEquals("partners", fk.getReferencedTable().getName());
            assertEquals(1, fk.getColumns().size());
            var column = fk.getColumns().getFirst();
            assertEquals("partner_id", column.getName());
            assertFalse(column.isNullable());
            assertFalse(column.isUnique());
            assertFalse(table.getUniqueKeys().values().stream().anyMatch(key ->
                    key.getColumns().size() == 1 && key.getColumns().getFirst().getName().equals("partner_id")));
            var index = table.getIndexes().get("idx_properties_city_status");
            assertNotNull(index);
            assertEquals(List.of("city", "status"), index.getColumns().stream().map(c -> c.getName()).toList());
            var type = table.getColumns().stream().filter(c -> c.getName().equals("property_type")).findFirst().orElseThrow();
            assertEquals("varchar(30)", type.getSqlType(metadata));
            var columns = table.getColumns().stream().collect(java.util.stream.Collectors.toMap(c -> c.getName(), c -> c));
            assertAll("Property schema contract",
                () -> assertTrue(columns.containsKey("ever_published")),
                () -> assertEquals("decimal(10,7)", columns.get("longitude").getSqlType(metadata), "longitude must be DECIMAL"),
                () -> assertTrue(columns.containsKey("description"), "description column is missing"),
                () -> assertEquals(java.util.Set.of("HOTEL","HOMESTAY","RESORT","VILLA"), java.util.Arrays.stream(Property.PropertyType.values()).map(Enum::name).collect(java.util.stream.Collectors.toSet())));
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void associationIsLazyAndDoesNotCascadeToPartner() throws Exception {
        var field = Property.class.getDeclaredField("partner");
        var association = field.getAnnotation(ManyToOne.class);
        assertNotNull(association);
        assertEquals(FetchType.LAZY, association.fetch());
        assertFalse(association.optional());
        assertArrayEquals(new CascadeType[0], association.cascade());
        var join = field.getAnnotation(JoinColumn.class);
        assertFalse(join.nullable());
        assertFalse(join.unique());
        assertFalse(join.updatable());
    }

    @Test
    void derivedQueryNamesResolveOwnerPath() throws Exception {
        var owner = new PartTree("findAllByPartner_Id", Property.class);
        assertEquals("partner.id", owner.getParts().iterator().next().getProperty().toDotPath());
        var detail = new PartTree("findByIdAndPartner_Id", Property.class);
        var paths = new ArrayList<String>();
        for (Part part : detail.getParts()) {
            paths.add(part.getProperty().toDotPath());
        }
        assertEquals(List.of("id", "partner.id"), paths);

        var status = new PartTree("findAllByStatus", Property.class);
        assertEquals("status", status.getParts().iterator().next().getProperty().toDotPath());
        var moderation = new PartTree("findAllByStatusAndPartner_Id", Property.class);
        var moderationPaths = new ArrayList<String>();
        for (Part part : moderation.getParts()) {
            moderationPaths.add(part.getProperty().toDotPath());
        }
        assertEquals(List.of("status", "partner.id"), moderationPaths);
        var locked = new PartTree("findLockedById", Property.class);
        assertEquals("id", locked.getParts().iterator().next().getProperty().toDotPath());
        var lock = PropertyRepository.class.getMethod("findLockedById", Long.class)
                .getAnnotation(org.springframework.data.jpa.repository.Lock.class);
        assertNotNull(lock);
        assertEquals(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE, lock.value());

        var catalogList = new PartTree("findAllByStatusAndPartner_Status", Property.class);
        var publicPaths = new ArrayList<String>();
        for (Part part : catalogList.getParts()) {
            publicPaths.add(part.getProperty().toDotPath());
        }
        assertEquals(List.of("status", "partner.status"), publicPaths);
        var catalogDetail = new PartTree("findByIdAndStatusAndPartner_Status", Property.class);
        var publicDetailPaths = new ArrayList<String>();
        for (Part part : catalogDetail.getParts()) {
            publicDetailPaths.add(part.getProperty().toDotPath());
        }
        assertEquals(List.of("id", "status", "partner.status"), publicDetailPaths);
    }
}
