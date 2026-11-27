package com.sporty.aviation.provider.aviationweather;

public record AviationWeatherAirport(
        String icaoId,
        String iataId,
        String name,
        String state,
        String country,
        Double lat,
        Double lon,
        Integer elev) {}
