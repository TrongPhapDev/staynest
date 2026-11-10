package vn.staynest.feature.booking;

import vn.staynest.feature.payment.gateway.PaymentGateway;

import java.util.List;
import java.util.concurrent.*;
import java.util.function.Function;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.payment.dto.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class PaymentInitiationMySqlIntegrationTest extends PaymentModelMySqlIntegrationTest {
    static final String URL = "https://gateway.example.invalid/checkout";

    static class TestGateway implements PaymentGateway {
        final PaymentRepository payments;
        final List<Request> calls = new CopyOnWriteArrayList<>();
        volatile Function<Request, Result> action = r -> new Result(Outcome.READY, URL);

        TestGateway(PaymentRepository payments) {
            this.payments = payments;
        }

        public Payment.PaymentMethod method() {
            return Payment.PaymentMethod.VNPAY;
        }

        public Result initiate(Request request) {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "Gateway must run outside DB transaction");
            assertTrue(payments.findByRequestRef(request.requestRef()).isPresent(),
                    "Reference must be committed before I/O");
            calls.add(request);
            return action.apply(request);
        }

        void reset() {
            calls.clear();
            action = r -> new Result(Outcome.READY, URL);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class GatewayConfig {
        @Bean
        TestGateway testPaymentGateway(PaymentRepository payments) {
            return new TestGateway(payments);
        }
    }

    @Autowired
    TestGateway gateway;
    @Autowired
    PaymentInitiationService initiation;

    @Override
    @BeforeEach
    void fixture() {
        super.fixture();
        gateway.reset();
    }

    PaymentInitiationService.Result initiate(User user, Long id, String key) {
        return as(user, () -> initiation.initiate(new InitiatePaymentRequest(id, Payment.PaymentMethod.VNPAY), key));
    }

    MockHttpServletRequestBuilder payAs(User user, Long id, String key, String method) {
        return post("/api/v1/guest/payments")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))))
                .contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", key)
                .content("{\"bookingId\":" + id + ",\"paymentMethod\":\"" + method + "\"}");
    }

    @Test
    void apiCreatesCommittedAttemptBeforeIoAndDoesNotConfirmOrReserveAgain() throws Exception {
        Long id = order("api-payment");
        mvc.perform(payAs(actor, id, "pay-key", "VNPAY")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode").value(201)).andExpect(jsonPath("$.data.amount").value(1500000))
                .andExpect(jsonPath("$.data.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.paymentUrl").value(URL))
                .andExpect(jsonPath("$.data.requestHash").doesNotExist())
                .andExpect(jsonPath("$.data.contactEmail").doesNotExist());
        assertEquals(1, gateway.calls.size());
        assertEquals(1, payments.count());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        assertNull(payments.findAll().getFirst().getPaidAt());
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
    }

    @Test
    void cachedReplayHashConflictAndDifferentKeyHaveExplicitResults() throws Exception {
        Long id = order("replay-payment");
        var first = initiate(actor, id, "Key");
        var replay = initiate(actor, id, "Key");
        assertEquals(200, replay.httpStatus());
        assertEquals(first.response(), replay.response());
        mvc.perform(payAs(actor, id, "Key", "MOMO")).andExpect(status().isConflict());
        mvc.perform(payAs(actor, id, "another", "VNPAY")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.activePaymentId").value(first.response().paymentId()));
        assertEquals(1, payments.count());
        assertEquals(1, gateway.calls.size());
    }

    @Test
    void timeoutThenSameKeyUsesSamePersistedReferenceAndCanRecover() {
        Long id = order("timeout-payment");
        gateway.action = r -> {
            throw new IllegalStateException("injected timeout");
        };
        var first = initiate(actor, id, "key");
        assertEquals(202, first.httpStatus());
        assertNull(first.response().paymentUrl());
        assertEquals(Payment.PaymentStatus.PENDING, first.response().paymentStatus());
        gateway.action = r -> new PaymentGateway.Result(PaymentGateway.Outcome.READY, URL);
        var retry = initiate(actor, id, "key");
        assertEquals(200, retry.httpStatus());
        assertEquals(first.response().requestRef(), retry.response().requestRef());
        assertEquals(1, payments.count());
        assertEquals(2, gateway.calls.size());
        assertEquals(gateway.calls.get(0).requestRef(), gateway.calls.get(1).requestRef());
    }

    @Test
    void verifiedDeclineReleasesPendingSlotButReplayDoesNotCreateNewAttempt() {
        Long id = order("declined-payment");
        gateway.action = r -> new PaymentGateway.Result(PaymentGateway.Outcome.REJECTED, null);
        var first = initiate(actor, id, "declined");
        assertEquals(Payment.PaymentStatus.FAILED, first.response().paymentStatus());
        assertTrue(payments.findByActiveBookingId(id).isEmpty());
        assertEquals(200, initiate(actor, id, "declined").httpStatus());
        assertEquals(1, gateway.calls.size());
        gateway.action = r -> new PaymentGateway.Result(PaymentGateway.Outcome.READY, URL);
        assertEquals(201, initiate(actor, id, "new-key").httpStatus());
        assertEquals(2, payments.count());
    }

    @Test
    void unavailableProviderCreatesNoAttemptAndDoesNotLeakOtherBookings() throws Exception {
        Long id = order("provider-missing");
        mvc.perform(payAs(actor, id, "key", "MOMO")).andExpect(status().isServiceUnavailable());
        assertEquals(0, payments.count());
        mvc.perform(payAs(owner(), id, "key", "MOMO")).andExpect(status().isForbidden());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void onlyGuestBookerMayInitiateThroughHttp() throws Exception {
        Long id = order("payment-owner");
        for (User user : List.of(owner(), namedUser("stranger-pay@example.com", User.UserRole.GUEST))) {
            mvc.perform(payAs(user, id, "key", "VNPAY")).andExpect(status().is(user.getRole() == User.UserRole.PARTNER ? 403 : 404));
        }
        mvc.perform(payAs(admin(), id, "key", "VNPAY")).andExpect(status().isForbidden());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void guestCanStillPayOwnBookingAfterCatalogIsHidden() {
        Long id = order("hidden-catalog");
        tx.executeWithoutResult(s -> {
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
        });
        assertEquals(201, initiate(actor, id, "pay").httpStatus());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
    }

    @Test
    void guestJwtCannotInitiateOrResumeAfterAccountIsPromotedToAdmin() throws Exception {
        Long id = order("promoted-guest-payment");
        assertEquals(201, initiate(actor, id, "initial").httpStatus());
        var promoted = namedUser("promoted-guest-pay@example.com", User.UserRole.GUEST);
        var oldGuestJwt = jwt().jwt(token -> token.subject(promoted.getEmail())
                        .claim("userId", promoted.getId()).claim("role", "GUEST"))
                .authorities(new SimpleGrantedAuthority("ROLE_GUEST"));
        tx.executeWithoutResult(s -> em.find(User.class, promoted.getId()).setRole(User.UserRole.ADMIN));

        mvc.perform(post("/api/v1/guest/payments").with(oldGuestJwt)
                        .header("Idempotency-Key", "foreign-payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingId\":" + id + ",\"paymentMethod\":\"VNPAY\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/guest/payments/booking/{id}/resume", id).with(oldGuestJwt))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/guest/payments/booking/{id}/resume", id)
                        .with(jwt().jwt(token -> token.subject(actor.getEmail()).claim("role", "GUEST"))
                                .authorities(new SimpleGrantedAuthority("ROLE_GUEST"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentUrl").value(URL));
        assertEquals(1, payments.count());
        assertEquals(1, gateway.calls.size());
    }

    @Test
    void staleAdminClaimAndLockedActorAreCheckedAgainstDatabase() throws Exception {
        Long id = order("stale-pay");
        var stranger = namedUser("stale-admin@example.com", User.UserRole.GUEST);
        mvc.perform(post("/api/v1/guest/payments")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(stranger.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))))
                .contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", "key")
                .content("{\"bookingId\":" + id + ",\"paymentMethod\":\"VNPAY\"}")).andExpect(status().isForbidden());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(payAs(actor, id, "key", "VNPAY")).andExpect(status().isForbidden());
        assertEquals(0, payments.count());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void atDeadlineExpiryCommitsBeforeInitiate409AndNoGatewayCall() throws Exception {
        Long id = order("due-initiate");
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        mvc.perform(payAs(actor, id, "key", "VNPAY")).andExpect(status().isConflict());
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertEquals(0, payments.count());
        assertTrue(gateway.calls.isEmpty());
        mvc.perform(payAs(actor, id, "key", "VNPAY")).andExpect(status().isConflict());
        released(5);
    }

    @Test
    void overdueReplayExpiresBookingButDoesNotCallGatewayAgain() {
        Long id = order("due-replay-payment");
        gateway.action = r -> PaymentGateway.Result.unknown();
        initiate(actor, id, "key");
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        assertThrows(ResourceConflictException.class, () -> initiate(actor, id, "key"));
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertEquals(1, payments.count());
        assertEquals(1, gateway.calls.size());
    }

    @Test
    void gatewayCompletingAfterDeadlineCannotReturnCheckoutUrlOrConfirmBooking() {
        Long id = order("slow-gateway");
        gateway.action = r -> {
            clock.time.set(r.expiresAt());
            return new PaymentGateway.Result(PaymentGateway.Outcome.READY, URL);
        };
        assertThrows(ResourceConflictException.class, () -> initiate(actor, id, "key"));
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertEquals(1, payments.count());
    }

    @Test
    void cancellationDuringGatewayIoDoesNotWaitForPaymentTransaction() throws Exception {
        Long id = order("cancel-during-io");
        var reached = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        gateway.action = r -> {
            pause(reached, release);
            return new PaymentGateway.Result(PaymentGateway.Outcome.READY, URL);
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var paying = pool
                    .submit(() -> assertThrows(ResourceConflictException.class, () -> initiate(actor, id, "key")));
            try {
                assertTrue(reached.await(10, TimeUnit.SECONDS));
                var cancelling = pool.submit(() -> cancel(actor, id, "Changed"));
                assertEquals("CANCELLED", cancelling.get(5, TimeUnit.SECONDS).booking().status());
                release.countDown();
                paying.get(15, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.CANCELLED, state(id));
        released(5);
    }

    @Test
    void sameKeyConcurrentRequestsShareOneAttemptAndSameGatewayIdentity() throws Exception {
        Long id = order("same-initiate");
        var barrier = new CyclicBarrier(2);
        gateway.action = r -> {
            try {
                barrier.await(10, TimeUnit.SECONDS);
            } catch (Exception ex) {
                throw new AssertionError(ex);
            }
            return new PaymentGateway.Result(PaymentGateway.Outcome.READY, URL);
        };
        var results = race(2, i -> initiate(actor, id, "same-key"));
        assertEquals(1, results.stream().filter(r -> r.httpStatus() == 201).count());
        assertEquals(1, payments.count());
        assertEquals(2, gateway.calls.size());
        assertEquals(1, gateway.calls.stream().map(PaymentGateway.Request::requestRef).distinct().count());
        assertEquals(results.get(0).response().paymentId(), results.get(1).response().paymentId());
    }

    @Test
    void differentKeysConcurrentRequestsOnlyOneAttemptAndGatewayInvocation() throws Exception {
        Long id = order("different-initiate");
        var results = race(2, i -> {
            try {
                return initiate(actor, id, "key-" + i).httpStatus();
            } catch (ActivePaymentConflictException ex) {
                return 409;
            }
        });
        assertEquals(1, results.stream().filter(code -> code == 201).count());
        assertEquals(1, results.stream().filter(code -> code == 409).count());
        assertEquals(1, payments.count());
        assertEquals(1, gateway.calls.size());
    }

    @Test
    void resultWriteFailureKeepsAttemptPendingAndRetryUsesOriginalReference() {
        Long id = order("result-failure");
        jdbc.execute(
                "CREATE TRIGGER payment_result_failure BEFORE UPDATE ON payments FOR EACH ROW BEGIN IF NEW.payment_url IS NOT NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected result failure'; END IF; END");
        PaymentInitiationService.Result first;
        try {
            first = initiate(actor, id, "key");
            assertEquals(202, first.httpStatus());
            assertNull(first.response().paymentUrl());
            assertNull(payments.findAll().getFirst().getPaymentUrl());
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS payment_result_failure");
        }
        var retry = initiate(actor, id, "key");
        assertEquals(200, retry.httpStatus());
        assertEquals(first.response().requestRef(), retry.response().requestRef());
        assertEquals(1, payments.count());
    }

    @Test
    void insertFailureRollsBackBeforeAnyGatewayIoThenRetryCanCreate() {
        Long id = order("insert-failure");
        jdbc.execute(
                "CREATE TRIGGER payment_insert_failure BEFORE INSERT ON payments FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected insert failure'");
        try {
            assertThrows(ResourceConflictException.class, () -> initiate(actor, id, "key"));
            assertEquals(0, payments.count());
            assertTrue(gateway.calls.isEmpty());
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS payment_insert_failure");
        }
        assertEquals(201, initiate(actor, id, "key").httpStatus());
        stock().forEach(row -> assertEquals(4, row.getRoomsAvailable()));
    }

    @Test
    void waitingForRootPastDeadlineExpiresInsteadOfCreatingAttempt() throws Exception {
        Long id = order("root-wait-pay");
        var reached = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                bookings.findLockedById(id).orElseThrow();
                pause(reached, release);
            }));
            try {
                assertTrue(reached.await(10, TimeUnit.SECONDS));
                var waiting = pool
                        .submit(() -> assertThrows(ResourceConflictException.class, () -> initiate(actor, id, "key")));
                awaitSqlLockWait();
                clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                waiting.get(15, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertEquals(0, payments.count());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void confirmedZeroPriceBookingCannotInitiate() throws Exception {
        open(5);
        tx.executeWithoutResult(s -> em.find(vn.staynest.feature.rateplan.RatePlan.class, rate.getId())
                .setPriceModifierPercent(new java.math.BigDecimal("-100")));
        Long id = create("free-payment", 1).booking().id();
        mvc.perform(payAs(actor, id, "key", "VNPAY")).andExpect(status().isConflict());
        assertEquals(0, payments.count());
        assertTrue(gateway.calls.isEmpty());
    }
}
