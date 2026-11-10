package vn.staynest.feature.roomtype;

import java.util.List;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.PartTree;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.user.User;
import static org.junit.jupiter.api.Assertions.*;

class RoomTypeMappingTest {
    @Test void offlineMetadataHasDecimalMoneyMandatoryParentFkAndIndex() {
        var registry = new StandardServiceRegistryBuilder().applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            var metadata = new MetadataSources(registry).addAnnotatedClass(RoomType.class).addAnnotatedClass(Property.class)
                    .addAnnotatedClass(Partner.class).addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class).buildMetadata();
            var table = metadata.getEntityBinding(RoomType.class.getName()).getTable();
            assertEquals("room_types", table.getName());
            var columns = table.getColumns().stream().collect(java.util.stream.Collectors.toMap(c -> c.getName(), c -> c));
            assertEquals("decimal(15,0)", columns.get("base_price").getSqlType(metadata));
            assertFalse(columns.get("property_id").isNullable()); assertFalse(columns.get("base_price").isNullable());
            assertFalse(columns.get("max_adults").isNullable()); assertFalse(columns.get("max_children").isNullable());
            var fk = table.getForeignKeys().values().stream().filter(f -> f.getName().equals("fk_room_types_property"))
                    .findFirst().orElseThrow();
            assertEquals("properties", fk.getReferencedTable().getName());
            assertEquals(List.of("property_id"), fk.getColumns().stream().map(c -> c.getName()).toList());
            assertNotEquals("CASCADE", String.valueOf(fk.getOnDeleteAction()));
            assertEquals(List.of("property_id", "status"), table.getIndexes().get("idx_room_types_property_status")
                    .getColumns().stream().map(c -> c.getName()).toList());
        } finally { StandardServiceRegistryBuilder.destroy(registry); }
    }
    @Test void relationshipIsLazyImmutableAndDoesNotCascadeToProperty() throws Exception {
        var field = RoomType.class.getDeclaredField("property");
        var relation = field.getAnnotation(ManyToOne.class); var join = field.getAnnotation(JoinColumn.class);
        assertEquals(FetchType.LAZY, relation.fetch()); assertFalse(relation.optional());
        assertEquals(0, relation.cascade().length); assertFalse(join.updatable()); assertFalse(join.unique());
    }
    @Test void derivedQueryScopesByPropertyId() {
        var tree = new PartTree("findAllByProperty_Id", RoomType.class);
        assertEquals("property.id", tree.getParts().iterator().next().getProperty().toDotPath());
        for (String method : List.of("findAllByProperty_IdAndStatusAndProperty_StatusAndProperty_Partner_Status",
                "findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status")) {
            var paths=new PartTree(method,RoomType.class).getParts().stream().map(p->p.getProperty().toDotPath()).toList();
            assertTrue(paths.containsAll(List.of("status","property.status","property.partner.status")));
        }
        assertEquals("id",new PartTree("findLockedById",RoomType.class).getParts().iterator().next().getProperty().toDotPath());
        try {
            assertEquals(LockModeType.PESSIMISTIC_WRITE,RoomTypeRepository.class.getMethod("findLockedById",Long.class)
                    .getAnnotation(org.springframework.data.jpa.repository.Lock.class).value());
        } catch (NoSuchMethodException ex) { fail(ex); }
    }
}
