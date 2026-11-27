package com.sporty.aviation.provider.aviationweather;

import com.sporty.aviation.model.Airport;
import org.springframework.stereotype.Component;

@Component
class AviationWeatherMapper {

    Airport toAirport(AviationWeatherAirport airport) {
        return new Airport(
                airport.icaoId(),
                airport.iataId(),
                airport.name() != null ? airport.name().strip() : null,
                airport.state(),
                airport.country(),
                airport.lat(),
                airport.lon(),
                airport.elev());
    }
}
