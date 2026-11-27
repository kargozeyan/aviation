package com.sporty.aviation.service;

import com.sporty.aviation.exception.AirportNotFoundException;
import com.sporty.aviation.model.Airport;
import com.sporty.aviation.provider.AirportGateway;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AirportService {

    private static final Logger log = LoggerFactory.getLogger(AirportService.class);

    private final AirportGateway airportGateway;

    public AirportService(AirportGateway airportGateway) {
        this.airportGateway = airportGateway;
    }

    public Airport getByIcao(String icao) {
        String normalizedIcao = icao.toUpperCase(Locale.ROOT);
        return airportGateway.findByIcao(normalizedIcao).orElseThrow(() -> {
            log.debug("Airport {} not found", normalizedIcao);
            return new AirportNotFoundException(icao);
        });
    }
}
