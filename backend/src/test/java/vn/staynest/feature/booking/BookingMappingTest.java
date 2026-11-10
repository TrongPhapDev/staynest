package vn.staynest.feature.booking;

import java.util.List;
import jakarta.persistence.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.query.parser.PartTree;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import static org.junit.jupiter.api.Assertions.*;

class BookingMappingTest {
    @Test
    void metadataHasNamedFksMoneyAndScopedUniqueKeys() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.hbm2ddl.auto", "none").build();
        try {
            var metadata = new MetadataSources(registry).addAnnotatedClass(User.class).addAnnotatedClass(vn.staynest.feature.catalog.MediaAsset.class).addAnnotatedClass(vn.staynest.feature.catalog.PropertyImage.class).addAnnotatedClass(vn.staynest.feature.catalog.RoomImage.class).addAnnotatedClass(vn.staynest.feature.catalog.Amenity.class).addAnnotatedClass(vn.staynest.feature.promotion.Promotion.class).addAnnotatedClass(Partner.class)
                    .addAnnotatedClass(Property.class).addAnnotatedClass(RoomType.class)
                    .addAnnotatedClass(RatePlan.class)
                    .addAnnotatedClass(CancellationPolicy.class).addAnnotatedClass(Booking.class)
                    .addAnnotatedClass(BookingDetail.class).addAnnotatedClass(BookingPolicySnapshot.class)
                    .addAnnotatedClass(vn.staynest.feature.payment.Payment.class).buildMetadata();
            var booking = metadata.getEntityBinding(Booking.class.getName()).getTable();
            assertEquals(List.of("user_id", "idempotency_key"), booking.getUniqueKeys().get("uk_bookings_user_key")
                    .getColumns().stream().map(c -> c.getName()).toList());
            for (String money : List.of("original_price", "discount_amount", "total_price")) {
                var column = booking.getColumns().stream().filter(c -> c.getName().equals(money)).findFirst()
                        .orElseThrow();
                assertEquals("decimal(15,0)", column.getSqlType(metadata));
                assertFalse(column.isNullable());
                if (money.equals("discount_amount")) {
                    assertEquals("0", column.getDefaultValue());
                }
            }
            for (var type : List.of(Booking.class, BookingDetail.class, BookingPolicySnapshot.class)) {
                var table = metadata.getEntityBinding(type.getName()).getTable();
                assertEquals(type == BookingPolicySnapshot.class ? 2 : type == Booking.class ? 4 : 3, table.getForeignKeys().size());
                table.getForeignKeys().values().forEach(fk -> {
                    assertTrue(fk.getName().startsWith("fk_book"));
                    assertNotEquals("CASCADE", String.valueOf(fk.getOnDeleteAction()));
                });
            }
            assertEquals(3, booking.getIndexes().size());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    void relationshipsAreOneWayLazyWithNoCascadeAndSnapshotsHaveNoSetters() {
        for (var type : List.of(Booking.class, BookingDetail.class, BookingPolicySnapshot.class)) {
            for (var field : type.getDeclaredFields()) {
                var many = field.getAnnotation(ManyToOne.class);
                var one = field.getAnnotation(OneToOne.class);
                if (many != null || one != null) {
                    assertEquals(FetchType.LAZY, many == null ? one.fetch() : many.fetch());
                    assertEquals(0, many == null ? one.cascade().length : many.cascade().length);
                    var composite = field.getAnnotation(JoinColumns.class);
                    if (composite != null) {
                        assertTrue(many == null ? one.optional() : many.optional());
                        assertEquals(2, composite.value().length);
                        for (var column : composite.value()) {
                            assertFalse(column.insertable());
                            assertFalse(column.updatable());
                        }
                    } else {
                        assertEquals(field.getName().equals("promotion"),field.getAnnotation(JoinColumn.class).nullable());
                        assertFalse(field.getAnnotation(JoinColumn.class).updatable());
                    }
                }
            }
            assertTrue(java.util.Arrays.stream(type.getMethods()).noneMatch(m -> m.getName().startsWith("set")));
        }
        assertTrue(BookingDetail.class.isAnnotationPresent(org.hibernate.annotations.Immutable.class));
        assertTrue(BookingPolicySnapshot.class.isAnnotationPresent(org.hibernate.annotations.Immutable.class));
    }

    @Test
    void derivedReplayAndDetailQueriesHaveCorrectScopesAndLock() throws Exception {
        assertEquals(List.of("user.id", "idempotencyKey"), new PartTree("findByUser_IdAndIdempotencyKey", Booking.class)
                .getParts().stream().map(p -> p.getProperty().toDotPath()).toList());
        assertEquals("booking.id", new PartTree("findAllByBooking_IdOrderByStayDateAsc", BookingDetail.class).getParts()
                .iterator().next().getProperty().toDotPath());
        assertEquals(LockModeType.PESSIMISTIC_WRITE, BookingRepository.class.getMethod("findLockedById", Long.class)
                .getAnnotation(org.springframework.data.jpa.repository.Lock.class).value());
    }
}
