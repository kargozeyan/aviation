package com.sporty.aviation.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.badRequest;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.spring6.circuitbreaker.configure.CircuitBreakerAspect;
import io.github.resilience4j.spring6.ratelimiter.configure.RateLimiterAspect;
import io.github.resilience4j.spring6.retry.configure.RetryAspect;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

class AirportControllerIT extends AbstractIT {

    private static final String PROVIDER_PATH = "/data/airport";
    private static final String CACHE_KEY_PREFIX = "aviation-weather-airports::";
    private static final RateLimiterConfig ONE_CALL_PER_HOUR = RateLimiterConfig.custom()
            .limitForPeriod(1)
            .limitRefreshPeriod(Duration.ofHours(1))
            .timeoutDuration(Duration.ZERO)
            .build();
    private static final String KJFK_JSON = """
            [{"icaoId": "KJFK", "iataId": "JFK", "name": "NEW YORK/JOHN F KENNEDY INTL", "state": "NY",
              "country": "US", "lat": 40.6399, "lon": -73.7787, "elev": 4}]
            """;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    private RateLimiterRegistry rateLimiterRegistry;

    @Autowired
    private RetryAspect retryAspect;

    @Autowired
    private CircuitBreakerAspect circuitBreakerAspect;

    @Autowired
    private RateLimiterAspect rateLimiterAspect;

    @Test
    void shouldReturnAirportFromProvider() {
        // given
        stubProvider("KJFK", okJson(KJFK_JSON));

        // when / then
        client.get()
                .uri("/v1/airports/KJFK")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.icao")
                .isEqualTo("KJFK")
                .jsonPath("$.iata")
                .isEqualTo("JFK")
                .jsonPath("$.name")
                .isEqualTo("NEW YORK/JOHN F KENNEDY INTL")
                .jsonPath("$.region")
                .isEqualTo("NY")
                .jsonPath("$.elevation")
                .isEqualTo(4);
    }

    @Test
    void shouldServeRepeatedLookupsFromCacheRegardlessOfCase() {
        // given
        stubProvider("KJFK", okJson(KJFK_JSON));

        // when
        client.get().uri("/v1/airports/kjfk").exchange().expectStatus().isOk();
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isOk();

        // then
        AVIATION_WEATHER.verify(1, providerRequest("KJFK"));
    }

    @Test
    void shouldKeepFoundAirportInRedisFor24Hours() {
        // given
        stubProvider("KJFK", okJson(KJFK_JSON));

        // when
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isOk();

        // then
        assertThat(timeToLive("KJFK")).isBetween(Duration.ofHours(24).minusMinutes(1), Duration.ofHours(24));
    }

    @Test
    void shouldCacheUnknownAirportFor10Minutes() {
        // given
        stubProvider("ZZZZ", aResponse().withStatus(204));

        // when
        client.get().uri("/v1/airports/ZZZZ").exchange().expectStatus().isNotFound();
        client.get().uri("/v1/airports/ZZZZ").exchange().expectStatus().isNotFound();

        // then
        AVIATION_WEATHER.verify(1, providerRequest("ZZZZ"));
        assertThat(timeToLive("ZZZZ")).isBetween(Duration.ofMinutes(9), Duration.ofMinutes(10));
    }

    @Test
    void shouldRejectInvalidIcaoWithoutCallingProvider() {
        // when / then
        client.get()
                .uri("/v1/airports/AB")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("ICAO code must be 4 letters or digits");
        AVIATION_WEATHER.verify(0, getRequestedFor(urlPathEqualTo(PROVIDER_PATH)));
    }

    @Test
    void shouldRetryAndSucceedWhenProviderFailsOnce() {
        // given
        AVIATION_WEATHER.stubFor(providerCall("KJFK")
                .inScenario("flaky provider")
                .whenScenarioStateIs(STARTED)
                .willReturn(serverError())
                .willSetStateTo("recovered"));
        AVIATION_WEATHER.stubFor(providerCall("KJFK")
                .inScenario("flaky provider")
                .whenScenarioStateIs("recovered")
                .willReturn(okJson(KJFK_JSON)));

        // when / then
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isOk();
        AVIATION_WEATHER.verify(2, providerRequest("KJFK"));
    }

    @Test
    void shouldReturnServiceUnavailableAfterThreeFailedAttempts() {
        // given
        stubProvider("KJFK", serverError());

        // when / then
        client.get()
                .uri("/v1/airports/KJFK")
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("Airport data provider is temporarily unavailable");
        AVIATION_WEATHER.verify(3, providerRequest("KJFK"));
    }

    @Test
    void shouldReturnServiceUnavailableWhenProviderTimesOut() {
        // given
        stubProvider("KJFK", okJson(KJFK_JSON).withFixedDelay(1_000));

        // when / then
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        AVIATION_WEATHER.verify(3, providerRequest("KJFK"));
    }

    @Test
    void shouldReturnBadGatewayWithoutRetryingWhenProviderRejectsRequest() {
        // given
        stubProvider("KJFK", badRequest());

        // when / then
        client.get()
                .uri("/v1/airports/KJFK")
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.BAD_GATEWAY)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("Upstream service rejected the request");
        AVIATION_WEATHER.verify(1, providerRequest("KJFK"));
    }

    @Test
    void shouldNotCacheProviderFailures() {
        // given
        stubProvider("KJFK", serverError());
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        stubProvider("KJFK", okJson(KJFK_JSON));

        // when / then
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isOk();
        AVIATION_WEATHER.verify(4, providerRequest("KJFK"));
    }

    @Test
    void shouldOpenCircuitBreakerAndStopCallingProviderAfterRepeatedFailures() {
        // given
        AVIATION_WEATHER.stubFor(get(urlPathEqualTo(PROVIDER_PATH)).willReturn(serverError()));
        List<String> failingLookups = List.of("FAA1", "FAA2", "FAA3", "FAA4");

        // when
        failingLookups.forEach(icao -> client.get()
                .uri("/v1/airports/" + icao)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        client.get().uri("/v1/airports/FAA5").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        // then
        assertThat(circuitBreaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
        AVIATION_WEATHER.verify(10, getRequestedFor(urlPathEqualTo(PROVIDER_PATH)));
        AVIATION_WEATHER.verify(0, providerRequest("FAA5"));
    }

    @Test
    void shouldCloseCircuitBreakerOnceProviderRecovers() {
        // given
        openCircuitBreaker();
        List<String> recoveryLookups = List.of("REC1", "REC2", "REC3", "REC4", "REC5");
        recoveryLookups.forEach(icao -> stubProvider(icao, okJson(airportJson(icao))));
        awaitCircuitBreakerState(CircuitBreaker.State.HALF_OPEN);

        // when
        recoveryLookups.forEach(icao -> client.get()
                .uri("/v1/airports/" + icao)
                .exchange()
                .expectStatus()
                .isOk());

        // then
        assertThat(circuitBreaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void shouldReopenCircuitBreakerWhenProviderIsStillFailing() {
        // given
        openCircuitBreaker();
        awaitCircuitBreakerState(CircuitBreaker.State.HALF_OPEN);

        // when
        client.get().uri("/v1/airports/STL1").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        client.get().uri("/v1/airports/STL2").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        // then
        assertThat(circuitBreaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
        AVIATION_WEATHER.verify(3, providerRequest("STL1"));
        AVIATION_WEATHER.verify(2, providerRequest("STL2"));
    }

    @Test
    void shouldReturnServiceUnavailableWithoutCallingProviderWhenRateLimitIsExceeded() {
        // given
        stubProvider("KJFK", okJson(KJFK_JSON));
        RateLimiter configured = rateLimiterRegistry.rateLimiter("aviationWeather");
        RateLimiter exhausted = RateLimiter.of("aviationWeather", ONE_CALL_PER_HOUR);
        exhausted.drainPermissions();
        rateLimiterRegistry.replace("aviationWeather", exhausted);

        try {
            // when / then
            client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            AVIATION_WEATHER.verify(0, providerRequest("KJFK"));
        } finally {
            rateLimiterRegistry.replace("aviationWeather", configured);
        }
    }

    @Test
    void shouldApplyRetryOutsideCircuitBreakerOutsideRateLimiter() {
        // when
        int retryOrder = retryAspect.getOrder();
        int circuitBreakerOrder = circuitBreakerAspect.getOrder();
        int rateLimiterOrder = rateLimiterAspect.getOrder();

        // then
        assertThat(retryOrder).isLessThan(circuitBreakerOrder);
        assertThat(circuitBreakerOrder).isLessThan(rateLimiterOrder);
    }

    @Test
    void shouldCountEveryRetryAttemptInCircuitBreaker() {
        // given
        stubProvider("KJFK", serverError());

        // when
        client.get().uri("/v1/airports/KJFK").exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        // then
        AVIATION_WEATHER.verify(3, providerRequest("KJFK"));
        assertThat(circuitBreaker().getMetrics().getNumberOfFailedCalls()).isEqualTo(3);
    }

    private void openCircuitBreaker() {
        AVIATION_WEATHER.stubFor(get(urlPathEqualTo(PROVIDER_PATH)).willReturn(serverError()));
        List.of("OUT1", "OUT2", "OUT3", "OUT4")
                .forEach(icao -> client.get()
                        .uri("/v1/airports/" + icao)
                        .exchange()
                        .expectStatus()
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(circuitBreaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    private void awaitCircuitBreakerState(CircuitBreaker.State state) {
        await().atMost(Duration.ofSeconds(3)).until(() -> circuitBreaker().getState() == state);
    }

    private CircuitBreaker circuitBreaker() {
        return circuitBreakerRegistry.circuitBreaker("aviationWeather");
    }

    private static String airportJson(String icao) {
        return """
                [{"icaoId": "%s", "name": "TEST AIRPORT"}]
                """.formatted(icao);
    }

    private static MappingBuilder providerCall(String icao) {
        return get(urlPathEqualTo(PROVIDER_PATH)).withQueryParam("ids", equalTo(icao));
    }

    private static void stubProvider(String icao, ResponseDefinitionBuilder response) {
        AVIATION_WEATHER.stubFor(providerCall(icao).willReturn(response));
    }

    private static RequestPatternBuilder providerRequest(String icao) {
        return getRequestedFor(urlPathEqualTo(PROVIDER_PATH)).withQueryParam("ids", equalTo(icao));
    }

    private Duration timeToLive(String icao) {
        return Duration.ofSeconds(redis.getExpire(CACHE_KEY_PREFIX + icao));
    }
}
