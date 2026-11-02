package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import vn.staynest.feature.payment.*;
import static org.junit.jupiter.api.Assertions.*;

   
                                                                            
                           
   
@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class PaymentModelMySqlIntegrationTest extends BookingCancellationIntegrationTest {
    @Autowired
    PaymentRepository payments;
    @Autowired
    PaymentAttemptFactory paymentFactory;

    @Override
    @BeforeEach
    void fixture() {
        payments.deleteAllInBatch();
        super.fixture();
    }

    Long order(String key) {
        open(5);
        return create(key, 1).booking().id();
    }

    Payment attempt(Long bookingId, String key, Payment.PaymentMethod method) {
        return tx.execute(s -> payments.saveAndFlush(paymentFactory.create(bookings.findById(bookingId).orElseThrow(),
                new PaymentAttemptCommand(bookingId, method, key), clock.instant())));
    }

    void failed(Payment p) {
        jdbc.update("UPDATE payments SET payment_status='FAILED' WHERE id=?", p.getId());
    }

    @Test
    void paymentStoresServerIntentGeneratedSlotAndStableReferenceWithoutChangingBookingOrStock() {
        Long id = order("payment-model");
        var p = attempt(id, "pay-key", Payment.PaymentMethod.VNPAY);
        var loaded = payments.findById(p.getId()).orElseThrow();
        assertEquals(new BigDecimal("1500000"), loaded.getAmount());
        assertEquals("VND", loaded.getCurrency());
        assertEquals(id, loaded.getActiveBookingId());
        assertEquals(Payment.PaymentStatus.PENDING, loaded.getPaymentStatus());
        assertEquals(p.getRequestRef(), loaded.getRequestRef());
        assertEquals(p.getId(), payments.findByRequestRef(p.getRequestRef()).orElseThrow().getId());
        assertEquals(p.getId(), payments.findByBooking_IdAndIdempotencyKey(id, "pay-key").orElseThrow().getId());
        assertEquals(p.getId(), payments.findByActiveBookingId(id).orElseThrow().getId());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
    }

    @Test
    void generatedColumnSchemaAndNamedConstraintsExistOnActualMysql() {
        var generated = jdbc.queryForMap(
                "SELECT EXTRA,GENERATION_EXPRESSION FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='payments' AND COLUMN_NAME='active_booking_id'");
        assertTrue(generated.get("EXTRA").toString().contains("STORED GENERATED"));
        assertTrue(generated.get("GENERATION_EXPRESSION").toString().contains("PENDING"));
        assertEquals(6, jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='payments' AND CONSTRAINT_TYPE='UNIQUE'",
                Integer.class));
        var fk = jdbc.queryForMap(
                "SELECT REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA=DATABASE() AND CONSTRAINT_NAME='fk_payments_booking'");
        assertEquals("bookings", fk.get("REFERENCED_TABLE_NAME"));
        assertEquals("id", fk.get("REFERENCED_COLUMN_NAME"));
        assertTrue(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='payments' AND CONSTRAINT_TYPE='CHECK'",
                Integer.class) > 0);
    }

    @Test
    void sameKeyDifferentPayloadCannotReplaceHistoricalIntentAndCaseIsPreserved() {
        Long id = order("key-scope");
        var p = attempt(id, "Key", Payment.PaymentMethod.VNPAY);
        failed(p);
        assertThrows(DataIntegrityViolationException.class, () -> attempt(id, "Key", Payment.PaymentMethod.MOMO));
        var lower = attempt(id, "key", Payment.PaymentMethod.MOMO);
        failed(lower);
        var second = create("other-booking", 1).booking().id();
        attempt(second, "Key", Payment.PaymentMethod.VNPAY);
        assertEquals(3, payments.count());
        assertEquals(p.getRequestHash(),
                payments.findByBooking_IdAndIdempotencyKey(id, "Key").orElseThrow().getRequestHash());
        assertNotEquals(p.getRequestHash(),
                new PaymentAttemptCommand(id, Payment.PaymentMethod.MOMO, "Key").requestHash());
    }

    @Test
    void concurrentDifferentKeysForOneBookingCannotCreateTwoPendingAttempts() throws Exception {
        Long id = order("pending-race");
        var results = race(2, i -> {
            try {
                attempt(id, "race-" + i, Payment.PaymentMethod.VNPAY);
                return true;
            } catch (DataIntegrityViolationException expected) {
                return false;
            }
        });
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, payments.count());
        assertNotNull(payments.findByActiveBookingId(id).orElseThrow());
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
    }

    @Test
    void concurrentSameKeyPersistsOneReferenceButModelDoesNotImplementReplayResponse() throws Exception {
        Long id = order("same-key-race");
        var results = race(2, i -> {
            try {
                attempt(id, "same", Payment.PaymentMethod.VNPAY);
                return true;
            } catch (DataIntegrityViolationException expected) {
                return false;
            }
        });
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, payments.count());
        assertEquals(payments.findByActiveBookingId(id).orElseThrow().getRequestRef(),
                payments.findByBooking_IdAndIdempotencyKey(id, "same").orElseThrow().getRequestRef());
    }

    @Test
    void manyFailedAttemptsHaveNullSlotAndOnlyOneNewPendingIsAllowed() {
        Long id = order("history");
        var first = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        failed(first);
        var second = attempt(id, "b", Payment.PaymentMethod.VNPAY);
        failed(second);
        var active = attempt(id, "c", Payment.PaymentMethod.VNPAY);
        assertNull(payments.findById(first.getId()).orElseThrow().getActiveBookingId());
        assertNull(payments.findById(second.getId()).orElseThrow().getActiveBookingId());
        assertEquals(List.of(first.getId(), second.getId(), active.getId()),
                payments.findAllByBooking_IdOrderByIdAsc(id).stream().map(Payment::getId).toList());
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE payments SET payment_status='PENDING' WHERE id=?", first.getId()));
        assertEquals(active.getId(), payments.findByActiveBookingId(id).orElseThrow().getId());
        int lockedCount = tx.execute(s -> payments.findAllLockedByBooking_IdOrderByIdAsc(id).size());
        assertEquals(3, lockedCount);
    }

    @Test
    void globalRequestAndRefundReferencesCannotBeReusedButNullsCanRepeat() {
        Long id = order("refs");
        var a = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        failed(a);
        var b = attempt(id, "b", Payment.PaymentMethod.VNPAY);
        failed(b);
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE payments SET request_ref=? WHERE id=?", a.getRequestRef(), b.getId()));
        jdbc.update("UPDATE payments SET refund_ref='refund-test-ref' WHERE id=?", a.getId());
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE payments SET refund_ref='refund-test-ref' WHERE id=?", b.getId()));
        assertNull(payments.findById(b.getId()).orElseThrow().getRefundRef());
        assertEquals(2, payments.count());
    }

    @Test
    void transactionReferenceIsUniquePerMethodNotPerEventOrBooking() {
        Long id = order("transaction-refs");
        var a = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        failed(a);
        var b = attempt(id, "b", Payment.PaymentMethod.VNPAY);
        failed(b);
        var c = attempt(id, "c", Payment.PaymentMethod.MOMO);
        failed(c);
        jdbc.update("UPDATE payments SET transaction_ref='provider-tx' WHERE id=?", a.getId());
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE payments SET transaction_ref='provider-tx' WHERE id=?", b.getId()));
        jdbc.update("UPDATE payments SET transaction_ref='provider-tx' WHERE id=?", c.getId());
        assertEquals(3, payments.count());
    }

    @Test
    void foreignKeyBlocksOrphansAndDeletingBookingWithPaymentHistory() {
        Long id = order("payment-fk");
        var p = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE payments SET booking_id=? WHERE id=?", Long.MAX_VALUE, p.getId()));
                                                                                       
                    
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            snapshots.deleteAllInBatch();
            details.deleteAllInBatch();
            bookings.deleteAllInBatch();
            bookings.flush();
        }));
        assertEquals(3, details.count());
        assertEquals(1, snapshots.count());
        assertEquals(1, bookings.count());
        assertEquals(1, payments.count());
    }

    @Test
    void mysqlChecksRejectInvalidMoneyCurrencyStatusAndRefundBounds() {
        Long id = order("payment-checks");
        var p = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        for (String set : List.of("amount=0", "amount=-1", "currency='USD'", "refund_amount=-1",
                "refund_amount=amount+1", "payment_status='BROKEN'", "payment_method='BROKEN'",
                "refund_reason='BROKEN'")) {
            assertMysqlCheck(() -> jdbc.update("UPDATE payments SET " + set + " WHERE id=?", p.getId()));
        }
        assertEquals(new BigDecimal("1500000"), payments.findById(p.getId()).orElseThrow().getAmount());
        assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE payments SET active_booking_id=123 WHERE id=?", p.getId()));
    }

    @Test
    void ormUpdatesCannotChangeOriginalAmountMethodOrIdentity() {
        Long id = order("immutable-intent");
        var p = attempt(id, "OriginalKey", Payment.PaymentMethod.VNPAY);
        tx.executeWithoutResult(s -> {
            var managed = payments.findById(p.getId()).orElseThrow();
            ReflectionTestUtils.setField(managed, "amount", BigDecimal.ONE);
            ReflectionTestUtils.setField(managed, "paymentMethod", Payment.PaymentMethod.MOMO);
            ReflectionTestUtils.setField(managed, "requestRef", "changed");
            ReflectionTestUtils.setField(managed, "idempotencyKey", "changed");
            ReflectionTestUtils.setField(managed, "requestHash", "0".repeat(64));
            ReflectionTestUtils.setField(managed, "paymentUrl", "https://example.invalid/test-fixture");
            payments.flush();
        });
        var reloaded = payments.findById(p.getId()).orElseThrow();
        assertEquals(p.getAmount(), reloaded.getAmount());
        assertEquals(p.getRequestRef(), reloaded.getRequestRef());
        assertEquals("OriginalKey", reloaded.getIdempotencyKey());
        assertEquals(p.getRequestHash(), reloaded.getRequestHash());
        assertEquals(Payment.PaymentMethod.VNPAY, reloaded.getPaymentMethod());
    }

    @Test
    void databaseFailureAfterAttemptInsertRollsBackSlotAndAllowsRetry() {
        Long id = order("payment-rollback");
        assertMysqlCheck(() -> tx.executeWithoutResult(s -> {
            payments.saveAndFlush(paymentFactory.create(bookings.findById(id).orElseThrow(),
                    new PaymentAttemptCommand(id, Payment.PaymentMethod.VNPAY, "retry-key"), clock.instant()));
            jdbc.update("UPDATE payments SET refund_amount=-1 WHERE booking_id=?", id);
        }));
        assertEquals(0, payments.count());
        assertTrue(payments.findByActiveBookingId(id).isEmpty());
        assertNotNull(attempt(id, "retry-key", Payment.PaymentMethod.VNPAY).getId());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        stock().forEach(row -> assertEquals(4, row.getRoomsAvailable()));
    }

    void assertMysqlCheck(Runnable action) {
        var error = assertThrows(DataAccessException.class, action::run);
        var sql = assertInstanceOf(java.sql.SQLException.class, error.getMostSpecificCause());
        assertEquals(3819, sql.getErrorCode(), "Must be MySQL CHECK violation, not arbitrary SQL failure");
    }
}
