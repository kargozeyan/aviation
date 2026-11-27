package com.sporty.aviation.exception;

public class AirportNotFoundException extends RuntimeException {

    public AirportNotFoundException(String icao) {
        super("Airport %s was not found".formatted(icao));
    }
}
