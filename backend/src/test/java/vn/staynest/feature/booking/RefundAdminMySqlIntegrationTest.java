package vn.staynest.feature.booking;

import vn.staynest.feature.payment.gateway.RefundGateway;
import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.user.User;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class, PaymentResultMySqlIntegrationTest.EventConfig.class,
        RefundMySqlIntegrationTest.RefundConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class RefundAdminMySqlIntegrationTest extends RefundMySqlIntegrationTest {
    Payment failedRefund(String key) {
        var p = cancelled(key);
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.REJECTED);
        refunds.process(p.getId());
        refundGateway.reset();
        return p;
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder retry(User user, Long id) {
        return post("/api/v1/admin/payments/" + id + "/refund-retry")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))));
    }

    @Test
    void adminApiRetriesFailedWithStoredIdentityAndDoesNotReleaseAgain() throws Exception {
        var p = failedRefund("admin-refund-success");
        String ref = loaded(p).getRefundRef();
        var amount = loaded(p).getRefundAmount();
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.refundRef").doesNotExist())
                .andExpect(jsonPath("$.data.transactionRef").doesNotExist())
                .andExpect(jsonPath("$.data.requestHash").doesNotExist());
        assertEquals(ref, refundGateway.calls.getFirst().refundRef());
        assertEquals(amount, refundGateway.calls.getFirst().amount());
        assertEquals(p.getId(), accepted(p.getBooking().getId()));
        released(5);
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isConflict());
        assertEquals(1, refundGateway.calls.size());
    }

    @Test
    void staleAdminClaimAndLockedAdminCannotResetFailedOrCallGateway() throws Exception {
        var p = failedRefund("admin-current-role");
        var stale = namedUser("stale-refund@example.com", User.UserRole.GUEST);
        mvc.perform(post("/api/v1/admin/payments/" + p.getId() + "/refund-retry")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(stale.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
        var admin = admin();
        tx.executeWithoutResult(s -> em.find(User.class, admin.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(retry(admin, p.getId())).andExpect(status().isForbidden());
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, loaded(p).getPaymentStatus());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void bookerAndPropertyOwnerAreForbiddenEvenWhenRefundIsFailed() throws Exception {
        var p = failedRefund("admin-only-refund");
        for (var user : List.of(actor, owner())) {
            mvc.perform(retry(user, p.getId())).andExpect(status().isForbidden());
        }
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, loaded(p).getPaymentStatus());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void pendingAndPaidAndUnknownPaymentCannotBeAdminRetried() throws Exception {
        var p = cancelled("admin-refund-pending");
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isConflict());
        mvc.perform(retry(admin(), Long.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(retry(admin(), 0L)).andExpect(status().isBadRequest());
        assertTrue(refundGateway.calls.isEmpty());
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
    }

    @Test
    void unknownResultReturns202AndRepeatedAdminRetryIs409UntilReconciled() throws Exception {
        var p = failedRefund("admin-refund-unknown");
        refundGateway.action = r -> RefundGateway.Result.unknown();
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.statusCode").value(202))
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUND_PENDING"));
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isConflict());
        assertEquals(1, refundGateway.calls.size());
        assertNull(loaded(p).getRefundedAt());
    }

    @Test
    void rejectionCanBeRetriedAgainUsingSameReferenceAndAmount() throws Exception {
        var p = failedRefund("admin-refund-rejected");
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.REJECTED);
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUND_FAILED"));
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.CONFIRMED);
        mvc.perform(retry(admin(), p.getId())).andExpect(status().isOk());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(1));
        released(5);
    }

    @Test
    void unavailableRefundCapabilityDoesNotChangeFailedIntent() {
        var p = failedRefund("admin-refund-unavailable");
        var empty = new RefundService(refundTransactions, new RefundGatewayRegistry(List.of()));
        assertThrows(PaymentUnavailableException.class, () -> as(admin(), () -> empty.retryAsAdmin(p.getId())));
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, loaded(p).getPaymentStatus());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void secondAdminDuringFirstIoGetsConflictRatherThanDuplicateDispatch() throws Exception {
        var p = failedRefund("two-admin-refund");
        var admin = admin();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        refundGateway.action = r -> {
            pause(entered, release);
            return echo(r, RefundGateway.Outcome.CONFIRMED);
        };
        try (var pool = Executors.newSingleThreadExecutor()) {
            var first = pool.submit(() -> as(admin, () -> refunds.retryAsAdmin(p.getId())));
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                mvc.perform(retry(admin, p.getId())).andExpect(status().isConflict());
                release.countDown();
                assertEquals(200, first.get(10, TimeUnit.SECONDS).httpStatus());
            } finally {
                release.countDown();
            }
        }
        assertEquals(1, refundGateway.calls.size());
        released(5);
    }

    @Test
    void roleRevokedDuringIoDoesNotDiscardVerifiedFinancialResultButNextRequestIsForbidden() throws Exception {
        var p = failedRefund("admin-revoked-io");
        var admin = admin();
        refundGateway.action = r -> {
            tx.executeWithoutResult(s -> em.find(User.class, admin.getId()).setRole(User.UserRole.GUEST));
            return echo(r, RefundGateway.Outcome.CONFIRMED);
        };
        mvc.perform(retry(admin, p.getId())).andExpect(status().isOk());
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        mvc.perform(retry(admin, p.getId())).andExpect(status().isForbidden());
        assertEquals(1, refundGateway.calls.size());
    }
}
