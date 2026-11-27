package com.sporty.aviation.service;

import com.sporty.aviation.exception.AirportNotFoundException;
import com.sporty.aviation.gateway.AirportGateway;
import com.sporty.aviation.model.Airport;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class AirportService {

    private final AirportGateway airportGateway;

    public AirportService(AirportGateway airportGateway) {
        this.airportGateway = airportGateway;
    }

    public Airport getByIcao(String icao) {
        String normalizedIcao = icao.toUpperCase(Locale.ROOT);
        return airportGateway.findByIcao(normalizedIcao).orElseThrow(() -> new AirportNotFoundException(icao));
    }
}
