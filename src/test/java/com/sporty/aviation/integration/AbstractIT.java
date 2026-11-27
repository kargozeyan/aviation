package com.sporty.aviation.integration;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.http.serviceclient.aviation-weather.read-timeout=500ms",
            "resilience4j.retry.instances.aviationWeather.wait-duration=10ms",
            "resilience4j.circuitbreaker.instances.aviationWeather.wait-duration-in-open-state=1s",
            "resilience4j.ratelimiter.instances.aviationWeather.limit-for-period=1000"
        })
public abstract class AbstractIT {

    @ServiceConnection
    protected static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8.12")).withExposedPorts(6379);

    protected static final WireMockServer AVIATION_WEATHER =
            new WireMockServer(wireMockConfig().dynamicPort());

    static {
        AVIATION_WEATHER.start();
    }

    @DynamicPropertySource
    static void aviationWeatherBaseUrl(DynamicPropertyRegistry registry) {
        registry.add("spring.http.serviceclient.aviation-weather.base-url", AVIATION_WEATHER::baseUrl);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    protected RestTestClient client;

    @BeforeEach
    void resetSharedState() {
        client = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
        AVIATION_WEATHER.resetAll();
        cacheManager.getCacheNames().stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::invalidate);
        circuitBreakerRegistry.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }
}
