package vn.staynest.feature.availability;

import java.util.List;
import java.time.LocalDate;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.PartTree;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.user.User;
import static org.junit.jupiter.api.Assertions.*;

class AvailabilityMappingTest {
    @Test
    void offlineMetadataHasUniqueRoomDateVersionDecimalAndRoomFk() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            var metadata = new MetadataSources(registry).addAnnotatedClass(RoomAvailability.class)
                    .addAnnotatedClass(RoomType.class)
                    .addAnnotatedClass(Property.class).addAnnotatedClass(Partner.class).addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class)
                    .buildMetadata();
            var table = metadata.getEntityBinding(RoomAvailability.class.getName()).getTable();
            assertEquals("room_availability", table.getName());
            var columns = table.getColumns().stream()
                    .collect(java.util.stream.Collectors.toMap(c -> c.getName(), c -> c));
            assertEquals("decimal(15,0)", columns.get("price_override").getSqlType(metadata));
            assertTrue(columns.get("price_override").isNullable());
            for (String field : List.of("room_type_id", "stay_date", "total_rooms", "rooms_available", "version",
                    "created_at")) {
                assertFalse(columns.get(field).isNullable());
            }
            assertEquals(List.of("room_type_id", "stay_date"), table.getUniqueKeys().get("uk_availability_room_date")
                    .getColumns().stream().map(c -> c.getName()).toList());
            var fk = table.getForeignKeys().values().stream()
                    .filter(f -> f.getName().equals("fk_availability_room_type")).findFirst().orElseThrow();
            assertEquals("room_types", fk.getReferencedTable().getName());
            assertNotEquals("CASCADE", String.valueOf(fk.getOnDeleteAction()));
            assertFalse(table.getChecks().isEmpty());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void associationAndDateAreImmutableAndVersionIsProviderManaged() throws Exception {
        var field = RoomAvailability.class.getDeclaredField("roomType");
        assertEquals(FetchType.LAZY, field.getAnnotation(ManyToOne.class).fetch());
        assertEquals(0, field.getAnnotation(ManyToOne.class).cascade().length);
        assertFalse(field.getAnnotation(JoinColumn.class).updatable());
        assertFalse(RoomAvailability.class.getDeclaredField("stayDate").getAnnotation(Column.class).updatable());
        assertNotNull(RoomAvailability.class.getDeclaredField("version").getAnnotation(Version.class));
    }

    @Test
    void derivedCalendarHasExclusiveUpperBoundAndWriteQueryHasLock() throws Exception {
        var tree = new PartTree("findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc",
                RoomAvailability.class);
        assertEquals(List.of("roomType.id", "stayDate", "stayDate"),
                tree.getParts().stream().map(p -> p.getProperty().toDotPath()).toList());
        assertEquals(org.springframework.data.repository.query.parser.Part.Type.LESS_THAN,
                tree.getParts().stream().toList().get(2).getType());
        assertEquals(LockModeType.PESSIMISTIC_WRITE,
                RoomAvailabilityRepository.class
                        .getMethod("findLockedByRoomType_IdAndStayDate", Long.class, LocalDate.class)
                        .getAnnotation(org.springframework.data.jpa.repository.Lock.class).value());
        var publicTree = new PartTree(
                "findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc",
                RoomAvailability.class);
        assertEquals(
                List.of("roomType.id", "stayDate", "stayDate", "roomType.status", "roomType.property.status",
                        "roomType.property.partner.status"),
                publicTree.getParts().stream().map(p -> p.getProperty().toDotPath()).toList());
    }
}
