package vn.staynest.feature.booking;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import vn.staynest.config.BookingExpirySchedulingConfig;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingExpirySchedulingTest {
    final BookingExpiryWorker worker = mock(BookingExpiryWorker.class);
    final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(BookingExpirySchedulingConfig.class)
            .withBean(BookingExpiryWorker.class, () -> worker)
            .withPropertyValues("app.booking.expiry.initial-delay-ms=600000");

    @Test
    void enabledSchedulerRegistersOneTaskAndDelegatesConfiguredBatch() {
        context.withPropertyValues("app.booking.expiry.batch-size=7").run(ctx -> {
            assertNull(ctx.getStartupFailure());
            assertEquals(1, ctx.getBean(ScheduledAnnotationBeanPostProcessor.class).getScheduledTasks().size());
            ctx.getBean(BookingExpirySchedulingConfig.ExpiryTick.class).tick();
            verify(worker).runBatch(7);
        });
    }

    @Test
    void disabledSchedulerHasNoTickOrSchedulingInfrastructure() {
        context.withPropertyValues("app.booking.expiry.enabled=false").run(ctx -> {
            assertNull(ctx.getStartupFailure());
            assertFalse(ctx.containsBean("bookingExpiryTick"));
            assertTrue(ctx.getBeansOfType(ScheduledAnnotationBeanPostProcessor.class).isEmpty());
            verifyNoInteractions(worker);
        });
    }

    @Test
    void invalidBatchAndDelayFailStartup() {
        context.withPropertyValues("app.booking.expiry.batch-size=201")
                .run(ctx -> assertNotNull(ctx.getStartupFailure()));
        context.withPropertyValues("app.booking.expiry.delay-ms=0").run(ctx -> assertNotNull(ctx.getStartupFailure()));
    }
}
