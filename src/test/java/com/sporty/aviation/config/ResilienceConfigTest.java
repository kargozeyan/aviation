package com.sporty.aviation.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class ResilienceConfigTest {

    private final ResilienceConfig resilienceConfig = new ResilienceConfig();

    @Test
    void shouldLogCircuitBreakerStateChanges(CapturedOutput output) {
        // given
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(
                CircuitBreakerConfig.ofDefaults(), resilienceConfig.circuitBreakerStateLogger());
        CircuitBreaker circuitBreaker = registry.circuitBreaker("provider");

        // when
        circuitBreaker.transitionToOpenState();

        // then
        assertThat(output).contains("Circuit breaker provider changed state: State transition from CLOSED to OPEN");
    }

    @Test
    void shouldLogEachRetryAttempt(CapturedOutput output) {
        // given
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(1))
                .build();
        Retry retry = RetryRegistry.of(config, resilienceConfig.retryLogger()).retry("provider");
        AtomicInteger calls = new AtomicInteger();

        // when
        String result = retry.executeSupplier(() -> {
            if (calls.incrementAndGet() < 3) {
                throw new IllegalStateException("provider timed out");
            }
            return "ok";
        });

        // then
        assertThat(result).isEqualTo("ok");
        assertThat(output)
                .contains("Retry provider attempt 1 after java.lang.IllegalStateException: provider timed out")
                .contains("Retry provider attempt 2 after java.lang.IllegalStateException: provider timed out");
    }
}
