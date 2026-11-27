package com.sporty.aviation.provider.aviationweather;

import static org.assertj.core.api.Assertions.assertThat;

import com.sporty.aviation.model.Airport;
import org.junit.jupiter.api.Test;

class AviationWeatherMapperTest {

    private final AviationWeatherMapper aviationWeatherMapper = new AviationWeatherMapper();

    @Test
    void shouldMapEveryField() {
        // given
        AviationWeatherAirport source = new AviationWeatherAirport(
                "KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);
        Airport expected = new Airport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);

        // when
        Airport airport = aviationWeatherMapper.toAirport(source);

        // then
        assertThat(airport).isEqualTo(expected);
    }

    @Test
    void shouldStripSurroundingWhitespaceFromName() {
        // given
        AviationWeatherAirport source = new AviationWeatherAirport(
                "EGLL", "LHR", "  LONDON/HEATHROW AIRPORT \n", "EN", "GB", 51.4719, -0.4638, 26);

        // when
        Airport airport = aviationWeatherMapper.toAirport(source);

        // then
        assertThat(airport.name()).isEqualTo("LONDON/HEATHROW AIRPORT");
    }

    @Test
    void shouldKeepMissingFieldsAsNull() {
        // given
        AviationWeatherAirport source = new AviationWeatherAirport("KQXZ", null, null, null, null, null, null, null);

        // when
        Airport airport = aviationWeatherMapper.toAirport(source);

        // then
        assertThat(airport).isEqualTo(new Airport("KQXZ", null, null, null, null, null, null, null));
    }
}
