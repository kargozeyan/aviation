package com.sporty.aviation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.sporty.aviation.model.Airport;
import com.sporty.aviation.service.AirportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AirportControllerTest {

    private static final Airport KJFK =
            new Airport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);

    @Mock
    private AirportService airportService;

    @InjectMocks
    private AirportController airportController;

    @Test
    void shouldReturnAirportFromService() {
        // given
        given(airportService.getByIcao("KJFK")).willReturn(KJFK);

        // when
        Airport airport = airportController.getByIcao("KJFK");

        // then
        assertThat(airport).isEqualTo(KJFK);
    }
}
