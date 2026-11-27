package com.sporty.aviation.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ResilienceConfig {

    private static final Logger log = LoggerFactory.getLogger(ResilienceConfig.class);

    @Bean
    public RegistryEventConsumer<CircuitBreaker> circuitBreakerStateLogger() {
        return onEachInstance(circuitBreaker -> circuitBreaker
                .getEventPublisher()
                .onStateTransition(event -> log.warn(
                        "Circuit breaker {} changed state: {}",
                        event.getCircuitBreakerName(),
                        event.getStateTransition())));
    }

    @Bean
    public RegistryEventConsumer<Retry> retryLogger() {
        return onEachInstance(retry -> retry.getEventPublisher()
                .onRetry(event -> log.warn(
                        "Retry {} attempt {} after {}",
                        event.getName(),
                        event.getNumberOfRetryAttempts(),
                        String.valueOf(event.getLastThrowable()))));
    }

    private static <T> RegistryEventConsumer<T> onEachInstance(Consumer<T> register) {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<T> event) {
                register.accept(event.getAddedEntry());
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<T> event) {}

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<T> event) {}
        };
    }
}
