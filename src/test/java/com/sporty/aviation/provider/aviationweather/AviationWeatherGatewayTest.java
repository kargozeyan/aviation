package com.sporty.aviation.provider.aviationweather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.sporty.aviation.model.Airport;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AviationWeatherGatewayTest {

    private static final AviationWeatherAirport PROVIDER_KJFK =
            new AviationWeatherAirport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);
    private static final Airport KJFK =
            new Airport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);

    @Mock
    private AviationWeatherFetcher aviationWeatherFetcher;

    @Mock
    private AviationWeatherMapper aviationWeatherMapper;

    @InjectMocks
    private AviationWeatherGateway aviationWeatherGateway;

    @Test
    void shouldReturnMappedAirportWhenFetcherFindsOne() {
        // given
        given(aviationWeatherFetcher.fetchByIcao("KJFK")).willReturn(Optional.of(PROVIDER_KJFK));
        given(aviationWeatherMapper.toAirport(PROVIDER_KJFK)).willReturn(KJFK);

        // when
        Optional<Airport> airport = aviationWeatherGateway.findByIcao("KJFK");

        // then
        assertThat(airport).contains(KJFK);
    }

    @Test
    void shouldReturnEmptyWithoutMappingWhenFetcherFindsNothing() {
        // given
        given(aviationWeatherFetcher.fetchByIcao("ZZZZ")).willReturn(Optional.empty());

        // when
        Optional<Airport> airport = aviationWeatherGateway.findByIcao("ZZZZ");

        // then
        assertThat(airport).isEmpty();
        then(aviationWeatherMapper).shouldHaveNoInteractions();
    }
}
