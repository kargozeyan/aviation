package com.sporty.aviation.provider.aviationweather;

import com.sporty.aviation.model.Airport;
import com.sporty.aviation.provider.AirportGateway;
import java.util.Optional;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

@Component
class AviationWeatherGateway implements AirportGateway {

    private static final String CACHE_NAME = "aviation-weather-airports";

    private final AviationWeatherFetcher aviationWeatherFetcher;
    private final AviationWeatherMapper aviationWeatherMapper;

    AviationWeatherGateway(AviationWeatherFetcher aviationWeatherFetcher, AviationWeatherMapper aviationWeatherMapper) {
        this.aviationWeatherFetcher = aviationWeatherFetcher;
        this.aviationWeatherMapper = aviationWeatherMapper;
    }

    @Override
    @Cacheable(cacheNames = CACHE_NAME)
    public Optional<Airport> findByIcao(String icao) {
        return aviationWeatherFetcher.fetchByIcao(icao).map(aviationWeatherMapper::toAirport);
    }
}
