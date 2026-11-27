package com.sporty.aviation.provider.aviationweather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AviationWeatherFetcherTest {

    private static final AviationWeatherAirport KJFK =
            new AviationWeatherAirport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);
    private static final AviationWeatherAirport KJFX =
            new AviationWeatherAirport("KJFX", null, "SOMEWHERE ELSE", "NY", "US", 40.0, -73.0, 10);

    private AviationWeatherClient aviationWeatherClient;
    private MeterRegistry meterRegistry;
    private AviationWeatherFetcher aviationWeatherFetcher;

    @BeforeEach
    void setUp() {
        aviationWeatherClient = mock(AviationWeatherClient.class);
        meterRegistry = new SimpleMeterRegistry();
        aviationWeatherFetcher = new AviationWeatherFetcher(aviationWeatherClient, meterRegistry);
    }

    @Test
    void shouldReturnAirportWhenResponseContainsExactMatch() {
        // given
        given(aviationWeatherClient.fetchAirports("KJFK")).willReturn(List.of(KJFX, KJFK));

        // when
        Optional<AviationWeatherAirport> airport = aviationWeatherFetcher.fetchByIcao("KJFK");

        // then
        assertThat(airport).contains(KJFK);
        assertThat(responses("found")).isEqualTo(1);
    }

    @Test
    void shouldMatchIcaoIgnoringCase() {
        // given
        given(aviationWeatherClient.fetchAirports("kjfk")).willReturn(List.of(KJFK));

        // when
        Optional<AviationWeatherAirport> airport = aviationWeatherFetcher.fetchByIcao("kjfk");

        // then
        assertThat(airport).contains(KJFK);
    }

    @Test
    void shouldReturnEmptyWhenResponseIsEmpty() {
        // given
        given(aviationWeatherClient.fetchAirports("ZZZZ")).willReturn(List.of());

        // when
        Optional<AviationWeatherAirport> airport = aviationWeatherFetcher.fetchByIcao("ZZZZ");

        // then
        assertThat(airport).isEmpty();
        assertThat(responses("empty")).isEqualTo(1);
    }

    @Test
    void shouldReturnEmptyWhenResponseHasNoBody() {
        // given
        given(aviationWeatherClient.fetchAirports("ZZZZ")).willReturn(null);

        // when
        Optional<AviationWeatherAirport> airport = aviationWeatherFetcher.fetchByIcao("ZZZZ");

        // then
        assertThat(airport).isEmpty();
        assertThat(responses("empty")).isEqualTo(1);
    }

    @Test
    void shouldReturnEmptyWhenNoAirportMatchesExactly() {
        // given
        given(aviationWeatherClient.fetchAirports("KJFK")).willReturn(List.of(KJFX));

        // when
        Optional<AviationWeatherAirport> airport = aviationWeatherFetcher.fetchByIcao("KJFK");

        // then
        assertThat(airport).isEmpty();
        assertThat(responses("no_match")).isEqualTo(1);
    }

    @Test
    void shouldRegisterEveryResponseCounterAtZero() {
        // given
        // the fetcher created in setUp

        // when
        double found = responses("found");
        double empty = responses("empty");
        double noMatch = responses("no_match");

        // then
        assertThat(found).isZero();
        assertThat(empty).isZero();
        assertThat(noMatch).isZero();
    }

    private double responses(String result) {
        return meterRegistry
                .get("aviationweather.responses")
                .tag("result", result)
                .counter()
                .count();
    }
}
