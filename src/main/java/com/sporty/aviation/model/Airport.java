package com.sporty.aviation.model;

public record Airport(
        String icao,
        String iata,
        String name,
        String region,
        String country,
        Double latitude,
        Double longitude,
        Integer elevation) {}
