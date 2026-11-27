package com.sporty.aviation.exception;

public class AirportDataProviderUnavailableException extends RuntimeException {

    public AirportDataProviderUnavailableException(Throwable cause) {
        super("Airport data provider is temporarily unavailable", cause);
    }
}
