package com.sporty.aviation.provider.aviationweather;

import com.sporty.aviation.exception.AirportDataProviderUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.HttpClientErrorException;

@Component
class AviationWeatherFetcher {

    private static final String AVIATION_WEATHER = "aviationWeather";

    private final AviationWeatherClient aviationWeatherClient;

    AviationWeatherFetcher(AviationWeatherClient aviationWeatherClient) {
        this.aviationWeatherClient = aviationWeatherClient;
    }

    @Retry(name = AVIATION_WEATHER, fallbackMethod = "unavailable")
    @CircuitBreaker(name = AVIATION_WEATHER)
    @RateLimiter(name = AVIATION_WEATHER)
    Optional<AviationWeatherAirport> fetchByIcao(String icao) {
        List<AviationWeatherAirport> response = aviationWeatherClient.fetchAirports(icao);

        if (CollectionUtils.isEmpty(response)) {
            return Optional.empty();
        }

        return response.stream()
                .filter(airport -> icao.equalsIgnoreCase(airport.icaoId()))
                .findFirst();
    }

    private Optional<AviationWeatherAirport> unavailable(String icao, Throwable cause) {
        // A 4xx other than 429 means our request was wrong, not that the provider is down: let it surface as a 500
        if (cause instanceof HttpClientErrorException e && !(e instanceof HttpClientErrorException.TooManyRequests)) {
            throw e;
        }

        throw new AirportDataProviderUnavailableException(cause);
    }
}
