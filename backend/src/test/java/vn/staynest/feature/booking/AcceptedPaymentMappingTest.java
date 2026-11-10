package vn.staynest.feature.booking;
import vn.staynest.feature.booking.dto.*;

import java.util.List;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.payment.Payment;
import static org.junit.jupiter.api.Assertions.*;

class AcceptedPaymentMappingTest {
    @Test
    void nullablePointerUsesBothPaymentIdAndBookingIdWithoutOwningThePrimaryKey() throws Exception {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            var metadata = new MetadataSources(registry).addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.roomtype.RoomType.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class).addAnnotatedClass(Partner.class)
                    .addAnnotatedClass(Property.class)
                    .addAnnotatedClass(Booking.class).addAnnotatedClass(Payment.class).buildMetadata();
            var root = metadata.getEntityBinding(Booking.class.getName()).getTable();
            var fk = root.getForeignKeys().values().stream()
                    .filter(f -> f.getName().equals("fk_bookings_confirmed_payment")).findFirst().orElseThrow();
            assertEquals("payments", fk.getReferencedTable().getName());
            assertEquals(List.of("confirmed_payment_id", "id"),
                    fk.getColumns().stream().map(c -> c.getName()).toList());
            assertEquals(List.of("id", "booking_id"),
                    fk.getReferencedColumns().stream().map(c -> c.getName()).toList());
            assertNotEquals("CASCADE", String.valueOf(fk.getOnDeleteAction()));
            assertTrue(root.getColumns().stream().filter(c -> c.getName().equals("confirmed_payment_id")).findFirst()
                    .orElseThrow().isNullable());
            assertFalse(root.getPrimaryKey().getColumns().getFirst().isNullable());
            var relation = Booking.class.getDeclaredField("confirmedPayment");
            assertEquals(FetchType.LAZY, relation.getAnnotation(OneToOne.class).fetch());
            assertEquals(0, relation.getAnnotation(OneToOne.class).cascade().length);
            for (var column : relation.getAnnotation(JoinColumns.class).value()) {
                assertFalse(column.insertable());
                assertFalse(column.updatable());
            }
            var mirror = Payment.class.getDeclaredField("owningBookingId").getAnnotation(Column.class);
            assertFalse(mirror.insertable());
            assertFalse(mirror.updatable());
            assertFalse(mirror.nullable());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void ordinaryPendingAndZeroPriceConfirmedDraftsHaveNoAcceptedPaymentByDefault() {
        try (var f = new BookingTestFixture()) {
            assertNull(f.draft().booking().getConfirmedPaymentId());
            var zero = f.factory.create(f.user, f.property, f.room, f.rate, f.command(), List.of(
                    new BookingNightPrice(f.in, java.math.BigDecimal.ZERO),
                    new BookingNightPrice(f.in.plusDays(1), java.math.BigDecimal.ZERO),
                    new BookingNightPrice(f.in.plusDays(2), java.math.BigDecimal.ZERO)), f.now).booking();
            assertEquals(Booking.BookingStatus.CONFIRMED, zero.getStatus());
            assertNull(zero.getConfirmedPaymentId());
            assertTrue(java.util.Arrays.stream(Booking.class.getMethods())
                    .noneMatch(m -> m.getName().equals("setConfirmedPaymentId")));
        }
    }
}
