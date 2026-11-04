package vn.staynest.feature.payment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import vn.staynest.config.RefundSchedulingConfig;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefundSchedulingTest {
    final RefundDispatchWorker worker=mock(RefundDispatchWorker.class);
    final ApplicationContextRunner context=new ApplicationContextRunner().withUserConfiguration(RefundSchedulingConfig.class)
            .withBean(RefundDispatchWorker.class,()->worker).withPropertyValues("app.payment.refund.initial-delay-ms=600000");
    @Test void enabledTickDelegatesConfiguredBatchAndRegistersOneTask() {
        context.withPropertyValues("app.payment.refund.enabled=true","app.payment.refund.batch-size=7").run(ctx->{assertNull(ctx.getStartupFailure());assertEquals(1,ctx.getBean(ScheduledAnnotationBeanPostProcessor.class).getScheduledTasks().size());ctx.getBean(RefundSchedulingConfig.RefundTick.class).tick();verify(worker).runBatch(7);});
    }
    @Test void disabledOrAbsentPropertyCreatesNoTick() {
        context.run(ctx->{assertNull(ctx.getStartupFailure());assertFalse(ctx.containsBean("refundDispatchTick"));});
        context.withPropertyValues("app.payment.refund.enabled=false").run(ctx->{assertNull(ctx.getStartupFailure());assertFalse(ctx.containsBean("refundDispatchTick"));});verifyNoInteractions(worker);
    }
    @Test void invalidSchedulingValuesFailStartup() {
        context.withPropertyValues("app.payment.refund.enabled=true","app.payment.refund.batch-size=201").run(ctx->assertNotNull(ctx.getStartupFailure()));
        context.withPropertyValues("app.payment.refund.enabled=true","app.payment.refund.delay-ms=0").run(ctx->assertNotNull(ctx.getStartupFailure()));
    }
}
