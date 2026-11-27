package com.sporty.aviation.provider.aviationweather;

import com.sporty.aviation.exception.AirportDataProviderUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.HttpClientErrorException;

@Component
class AviationWeatherFetcher {

    private static final Logger log = LoggerFactory.getLogger(AviationWeatherFetcher.class);

    private static final String AVIATION_WEATHER = "aviationWeather";

    private final AviationWeatherClient aviationWeatherClient;
    private final Counter foundResponses;
    private final Counter emptyResponses;
    private final Counter noMatchResponses;

    AviationWeatherFetcher(AviationWeatherClient aviationWeatherClient, MeterRegistry meterRegistry) {
        this.aviationWeatherClient = aviationWeatherClient;
        this.foundResponses = responsesCounter(meterRegistry, "found");
        this.emptyResponses = responsesCounter(meterRegistry, "empty");
        this.noMatchResponses = responsesCounter(meterRegistry, "no_match");
    }

    @Retry(name = AVIATION_WEATHER, fallbackMethod = "unavailable")
    @CircuitBreaker(name = AVIATION_WEATHER)
    @RateLimiter(name = AVIATION_WEATHER)
    Optional<AviationWeatherAirport> fetchByIcao(String icao) {
        log.debug("Fetching airport {} from AviationWeather", icao);
        List<AviationWeatherAirport> response = aviationWeatherClient.fetchAirports(icao);

        if (CollectionUtils.isEmpty(response)) {
            log.debug("AviationWeather has no airport {}", icao);
            emptyResponses.increment();
            return Optional.empty();
        }

        Optional<AviationWeatherAirport> airport = response.stream()
                .filter(candidate -> icao.equalsIgnoreCase(candidate.icaoId()))
                .findFirst();

        if (airport.isEmpty()) {
            log.debug("AviationWeather has no exact match for airport {} ({} results returned)", icao, response.size());
            noMatchResponses.increment();
        } else {
            foundResponses.increment();
        }

        return airport;
    }

    private Optional<AviationWeatherAirport> unavailable(String icao, Throwable cause) {
        // A 4xx other than 429 means our request was wrong, not that the provider is down: let it surface as a 500
        if (cause instanceof HttpClientErrorException e && !(e instanceof HttpClientErrorException.TooManyRequests)) {
            log.error("AviationWeather rejected the request for airport {}: {}", icao, e.getStatusCode());
            throw e;
        }

        log.warn("AviationWeather unavailable for airport {}: {}", icao, cause.toString());
        throw new AirportDataProviderUnavailableException(cause);
    }

    private static Counter responsesCounter(MeterRegistry meterRegistry, String result) {
        return Counter.builder("aviationweather.responses")
                .description("Successful AviationWeather responses, by whether they contained the requested airport")
                .tag("result", result)
                .register(meterRegistry);
    }
}
