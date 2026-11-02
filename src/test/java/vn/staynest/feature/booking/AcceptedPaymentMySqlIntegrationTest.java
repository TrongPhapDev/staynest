package vn.staynest.feature.booking;

import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.test.util.ReflectionTestUtils;
import vn.staynest.feature.payment.Payment;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

   
                                                                              
                                 
   
@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class AcceptedPaymentMySqlIntegrationTest extends PaymentHistoryMySqlIntegrationTest {
    @Override
    @BeforeEach
    void fixture() {
                                                                                 
                                    
        jdbc.update("UPDATE bookings SET confirmed_payment_id=NULL WHERE confirmed_payment_id IS NOT NULL");
        super.fixture();
    }

    Long accepted(Long id) {
        return bookings.findById(id).orElseThrow().getConfirmedPaymentId();
    }

    @Test
    void actualMysqlHasCompositeNamedForeignKeyWithNullablePointerAndRestrictDelete() {
        var columns = jdbc.queryForList(
                "SELECT COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA=DATABASE() AND CONSTRAINT_NAME='fk_bookings_confirmed_payment' ORDER BY ORDINAL_POSITION");
        assertEquals(2, columns.size());
        assertEquals("confirmed_payment_id", columns.get(0).get("COLUMN_NAME"));
        assertEquals("id", columns.get(0).get("REFERENCED_COLUMN_NAME"));
        assertEquals("id", columns.get(1).get("COLUMN_NAME"));
        assertEquals("booking_id", columns.get(1).get("REFERENCED_COLUMN_NAME"));
        columns.forEach(c -> assertEquals("payments", c.get("REFERENCED_TABLE_NAME")));
        String deleteRule = jdbc.queryForObject(
                "SELECT DELETE_RULE FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND CONSTRAINT_NAME='fk_bookings_confirmed_payment'",
                String.class);
        assertTrue(Set.of("RESTRICT", "NO ACTION").contains(deleteRule));
        assertEquals("YES", jdbc.queryForObject(
                "SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='bookings' AND COLUMN_NAME='confirmed_payment_id'",
                String.class));
        assertEquals("NO", jdbc.queryForObject(
                "SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='bookings' AND COLUMN_NAME='id'",
                String.class));
        assertEquals("NO", jdbc.queryForObject(
                "SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='payments' AND COLUMN_NAME='booking_id'",
                String.class));
    }

    @Test
    void existingPaymentOfOtherBookingAndMissingPaymentAreBothRejectedByDatabase() {
        Long a = order("wrong-accepted-a");
        Long b = create("wrong-accepted-b", 1).booking().id();
        var foreign = attempt(b, "b-pay", Payment.PaymentMethod.VNPAY);
        assertSqlCode(1452,
                () -> jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", foreign.getId(), a));
        assertSqlCode(1452,
                () -> jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", Long.MAX_VALUE, a));
        assertNull(accepted(a));
        assertEquals(Booking.BookingStatus.PENDING, state(a));
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(2L, row.getVersion());
        });
    }

    @Test
    void ormScalarUpdatePersistsCorrectReferenceWithoutChangingGeneratedBookingIdOrStatus() {
        Long id = order("own-accepted");
        var p = attempt(id, "own", Payment.PaymentMethod.VNPAY);
        tx.executeWithoutResult(s -> {
            var root = bookings.findLockedById(id).orElseThrow();
            ReflectionTestUtils.setField(root, "confirmedPaymentId", p.getId());
            bookings.flush();
        });
        assertEquals(p.getId(), accepted(id));
        assertEquals(id, bookings.findById(id).orElseThrow().getId());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        assertEquals(Payment.PaymentStatus.PENDING, payments.findById(p.getId()).orElseThrow().getPaymentStatus());
        assertEquals(1, bookings.count());
    }

    @Test
    void acceptedPaymentCannotBeDeletedOrMovedToAnotherBooking() {
        Long id = order("restrict-accepted");
        Long other = create("restrict-other", 1).booking().id();
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", p.getId(), id);
        assertSqlCode(1451, () -> jdbc.update("DELETE FROM payments WHERE id=?", p.getId()));
        assertSqlCode(1451, () -> jdbc.update("UPDATE payments SET booking_id=? WHERE id=?", other, p.getId()));
        assertEquals(p.getId(), accepted(id));
        assertEquals(1, payments.count());
    }

    @Test
    void failureAfterSettingPointerRollsBackReferenceAndLeavesBookingAndStockUntouched() {
        Long id = order("accepted-rollback");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        assertSqlCode(3819, () -> tx.executeWithoutResult(s -> {
            jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", p.getId(), id);
            jdbc.update("UPDATE payments SET refund_amount=-1 WHERE id=?", p.getId());
        }));
        assertNull(accepted(id));
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        assertEquals(java.math.BigDecimal.ZERO, payments.findById(p.getId()).orElseThrow().getRefundAmount());
    }

    @Test
    void historyReturnsExplicitAcceptedPointerEvenWhenItsAttemptIsOutsideCurrentPage() throws Exception {
        Long id = order("accepted-history");
        var accepted = attempt(id, "first", Payment.PaymentMethod.VNPAY);
        failed(accepted);
        var middle = attempt(id, "second", Payment.PaymentMethod.VNPAY);
        failed(middle);
        var late = attempt(id, "third", Payment.PaymentMethod.VNPAY);
        failed(late);
        var timestamp = java.sql.Timestamp.from(clock.instant());
        jdbc.update("UPDATE payments SET payment_status='SUCCESS',paid_at=?,transaction_ref=? WHERE id=?", timestamp,
                "fixture-accepted-" + accepted.getId(), accepted.getId());
        jdbc.update(
                "UPDATE payments SET payment_status='REFUND_PENDING',paid_at=?,refund_amount=amount,refund_reason='DUPLICATE_PAYMENT',transaction_ref=? WHERE id=?",
                timestamp, "fixture-late-" + late.getId(), late.getId());
        jdbc.update("UPDATE bookings SET status='CONFIRMED',expires_at=NULL,confirmed_payment_id=? WHERE id=?",
                accepted.getId(), id);
        var page = history(actor, id, 0, 1);
        assertEquals(accepted.getId(), page.acceptedPaymentId());
        assertEquals(late.getId(), page.attempts().content().getFirst().paymentId());
        assertEquals(3, page.attempts().meta().totalElements());
        for (var viewer : List.of(actor, owner(), admin())) {
            mvc.perform(historyHttp(viewer, id).param("size", "1")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.acceptedPaymentId").value(accepted.getId()))
                    .andExpect(jsonPath("$.data.confirmedPayment").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].requestHash").doesNotExist());
        }
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void historyDoesNotInferAcceptedPaymentFromSuccessWhenPointerIsNull() {
        Long id = order("success-not-accepted");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        jdbc.update("UPDATE payments SET payment_status='SUCCESS',paid_at=? WHERE id=?",
                java.sql.Timestamp.from(clock.instant()), p.getId());
        assertNull(history(actor, id, 0, 10).acceptedPaymentId());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
    }

    @Test
    void publicCreateAndInitiateDtosRejectClientProvidedAcceptedPointer() throws Exception {
        Long id = order("pointer-input");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        mvc.perform(
                http("forged-create", 1).content(body(1).replace("}", ",\"confirmedPaymentId\":" + p.getId() + "}")))
                .andExpect(status().isBadRequest());
        mvc.perform(payAs(actor, id, "forged-payment", "VNPAY").content(
                "{\"bookingId\":" + id + ",\"paymentMethod\":\"VNPAY\",\"confirmedPaymentId\":" + p.getId() + "}"))
                .andExpect(status().isBadRequest());
        assertNull(accepted(id));
        assertEquals(1, payments.count());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void assigningPointerFirstMakesConcurrentPaymentDeleteWaitAndThenFail() throws Exception {
        Long id = order("assign-before-delete");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var assign = pool.submit(() -> tx.executeWithoutResult(s -> {
                jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", p.getId(), id);
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var deleting = pool.submit(
                        () -> assertSqlCode(1451, () -> jdbc.update("DELETE FROM payments WHERE id=?", p.getId())));
                awaitSqlLockWait();
                release.countDown();
                assign.get(10, TimeUnit.SECONDS);
                deleting.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(p.getId(), accepted(id));
        assertEquals(1, payments.count());
    }

    @Test
    void deletingPaymentFirstMakesConcurrentPointerUpdateWaitAndThenFail() throws Exception {
        Long id = order("delete-before-assign");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var deleting = pool.submit(() -> tx.executeWithoutResult(s -> {
                jdbc.update("DELETE FROM payments WHERE id=?", p.getId());
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var assign = pool.submit(() -> assertSqlCode(1452,
                        () -> jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", p.getId(), id)));
                awaitSqlLockWait();
                release.countDown();
                deleting.get(10, TimeUnit.SECONDS);
                assign.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertNull(accepted(id));
        assertEquals(0, payments.count());
    }

    void assertSqlCode(int expected, Runnable action) {
        var error = assertThrows(DataAccessException.class, action::run);
        var sql = assertInstanceOf(java.sql.SQLException.class, error.getMostSpecificCause());
        assertEquals(expected, sql.getErrorCode());
    }
}
