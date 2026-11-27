package com.sporty.aviation.gateway;

import com.sporty.aviation.model.Airport;
import java.util.Optional;

public interface AirportGateway {

    Optional<Airport> findByIcao(String icao);
}
