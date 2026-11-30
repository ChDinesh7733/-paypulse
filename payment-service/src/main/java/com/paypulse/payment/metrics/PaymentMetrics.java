package com.paypulse.payment.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Custom FinTech business metrics for Prometheus monitoring.
 */
@Component
public class PaymentMetrics {

    private final Counter paymentSuccessCounter;
    private final Counter paymentFailedCounter;
    private final Counter paymentCompensatedCounter;
    private final Timer sagaExecutionTimer;

    public PaymentMetrics(MeterRegistry registry) {
        this.paymentSuccessCounter = Counter.builder("paypulse_payment_settlements_total")
                .tag("status", "SUCCESS")
                .description("Total successful payments settled through Saga")
                .register(registry);

        this.paymentFailedCounter = Counter.builder("paypulse_payment_settlements_total")
                .tag("status", "FAILED")
                .description("Total failed payment settlements")
                .register(registry);

        this.paymentCompensatedCounter = Counter.builder("paypulse_payment_settlements_total")
                .tag("status", "COMPENSATED")
                .description("Total transactions undergoing backward compensation rollback")
                .register(registry);

        this.sagaExecutionTimer = Timer.builder("paypulse_saga_execution_duration_seconds")
                .description("Duration taken to complete end-to-end Saga settlement workflow")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(registry);
    }

    public void recordSuccess(long durationMs) {
        paymentSuccessCounter.increment();
        sagaExecutionTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void recordFailure() {
        paymentFailedCounter.increment();
    }

    public void recordCompensated() {
        paymentCompensatedCounter.increment();
    }
}
