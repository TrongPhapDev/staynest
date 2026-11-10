package vn.staynest.feature.payment;

import java.util.List;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.PartTree;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import static org.junit.jupiter.api.Assertions.*;

class PaymentMappingTest {
    @Test
    void metadataDefinesGeneratedUniqueSlotMoneyAndNamedRestrictForeignKey() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            var metadata = new MetadataSources(registry).addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.roomtype.RoomType.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class).addAnnotatedClass(Partner.class)
                    .addAnnotatedClass(Property.class)
                    .addAnnotatedClass(Booking.class).addAnnotatedClass(Payment.class).buildMetadata();
            var table = metadata.getEntityBinding(Payment.class.getName()).getTable();
            assertEquals(6, table.getUniqueKeys().size());
            assertEquals(List.of("booking_id", "idempotency_key"), table.getUniqueKeys().get("uk_payments_booking_key")
                    .getColumns().stream().map(c -> c.getName()).toList());
            assertEquals(List.of("active_booking_id"), table.getUniqueKeys().get("uk_payments_active_booking")
                    .getColumns().stream().map(c -> c.getName()).toList());
            for (String money : List.of("amount", "refund_amount")) {
                var column = table.getColumns().stream().filter(c -> c.getName().equals(money)).findFirst()
                        .orElseThrow();
                assertEquals("decimal(15,0)", column.getSqlType(metadata));
                assertFalse(column.isNullable());
            }
            assertEquals(1, table.getForeignKeys().size());
            var fk = table.getForeignKeys().values().iterator().next();
            assertEquals("fk_payments_booking", fk.getName());
            assertNotEquals("CASCADE", String.valueOf(fk.getOnDeleteAction()));
            assertTrue(table.getColumns().stream().filter(c -> c.getName().equals("active_booking_id")).findFirst()
                    .orElseThrow().getSqlType(metadata).contains("generated always"));
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void oneWayLazyMappingKeepsIntentAndGeneratedColumnImmutable() throws Exception {
        var booking = Payment.class.getDeclaredField("booking");
        assertEquals(FetchType.LAZY, booking.getAnnotation(ManyToOne.class).fetch());
        assertEquals(0, booking.getAnnotation(ManyToOne.class).cascade().length);
        for (String field : List.of("booking", "requestRef", "idempotencyKey", "requestHash", "amount", "currency",
                "paymentMethod", "createdAt")) {
            var f = Payment.class.getDeclaredField(field);
            assertFalse(field.equals("booking") ? f.getAnnotation(JoinColumn.class).updatable()
                    : f.getAnnotation(Column.class).updatable());
        }
        var generated = Payment.class.getDeclaredField("activeBookingId").getAnnotation(Column.class);
        assertFalse(generated.insertable());
        assertFalse(generated.updatable());
    }

    @Test
    void derivedQueriesScopeAttemptsToBookingAndLockInIdOrder() throws Exception {
        assertEquals(List.of("booking.id", "idempotencyKey"),
                new PartTree("findByBooking_IdAndIdempotencyKey", Payment.class).getParts().stream()
                        .map(p -> p.getProperty().toDotPath()).toList());
        assertEquals("activeBookingId", new PartTree("findByActiveBookingId", Payment.class).getParts().iterator()
                .next().getProperty().toDotPath());
        var locked = new PartTree("findAllLockedByBooking_IdOrderByIdAsc", Payment.class);
        assertEquals("booking.id", locked.getParts().iterator().next().getProperty().toDotPath());
        assertTrue(locked.getSort().getOrderFor("id").isAscending());
        assertEquals(LockModeType.PESSIMISTIC_WRITE,
                PaymentRepository.class.getMethod("findAllLockedByBooking_IdOrderByIdAsc", Long.class)
                        .getAnnotation(org.springframework.data.jpa.repository.Lock.class).value());
    }
}
