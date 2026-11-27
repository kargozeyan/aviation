package com.sporty.aviation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.sporty.aviation.exception.AirportNotFoundException;
import com.sporty.aviation.model.Airport;
import com.sporty.aviation.provider.AirportGateway;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AirportServiceTest {

    private static final Airport KJFK =
            new Airport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);

    @Mock
    private AirportGateway airportGateway;

    @InjectMocks
    private AirportService airportService;

    @Test
    void shouldReturnAirportWhenGatewayFindsIt() {
        // given
        given(airportGateway.findByIcao("KJFK")).willReturn(Optional.of(KJFK));

        // when
        Airport airport = airportService.getByIcao("KJFK");

        // then
        assertThat(airport).isEqualTo(KJFK);
    }

    @Test
    void shouldLookUpIcaoInUpperCase() {
        // given
        given(airportGateway.findByIcao("KJFK")).willReturn(Optional.of(KJFK));

        // when
        Airport airport = airportService.getByIcao("kjfk");

        // then
        assertThat(airport).isEqualTo(KJFK);
        then(airportGateway).should().findByIcao("KJFK");
    }

    @Test
    void shouldThrowAirportNotFoundExceptionWhenGatewayFindsNothing() {
        // given
        given(airportGateway.findByIcao("ZZZZ")).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> airportService.getByIcao("zzzz"))
                .isInstanceOf(AirportNotFoundException.class)
                .hasMessage("Airport zzzz was not found");
    }
}
