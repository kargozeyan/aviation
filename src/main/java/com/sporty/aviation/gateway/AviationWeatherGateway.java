package com.sporty.aviation.gateway;

import com.sporty.aviation.client.AviationWeatherClient;
import com.sporty.aviation.config.CacheConfig;
import com.sporty.aviation.model.Airport;
import com.sporty.aviation.model.AviationWeatherAirport;
import java.util.List;
import java.util.Optional;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class AviationWeatherGateway implements AirportGateway {

    private final AviationWeatherClient aviationWeatherClient;

    public AviationWeatherGateway(AviationWeatherClient aviationWeatherClient) {
        this.aviationWeatherClient = aviationWeatherClient;
    }

    @Override
    @Cacheable(cacheNames = CacheConfig.AVIATION_WEATHER_AIRPORTS)
    public Optional<Airport> findByIcao(String icao) {
        List<AviationWeatherAirport> response = aviationWeatherClient.fetchAirports(icao);

        if (CollectionUtils.isEmpty(response)) {
            return Optional.empty();
        }

        return response.stream()
                .filter(airport -> icao.equalsIgnoreCase(airport.icaoId()))
                .findFirst()
                .map(AviationWeatherGateway::toAirport);
    }

    private static Airport toAirport(AviationWeatherAirport airport) {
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
