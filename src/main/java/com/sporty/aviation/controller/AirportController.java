package com.sporty.aviation.controller;

import com.sporty.aviation.model.Airport;
import com.sporty.aviation.service.AirportService;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/airports")
public class AirportController {

    private final AirportService airportService;

    public AirportController(AirportService airportService) {
        this.airportService = airportService;
    }

    @GetMapping("/{icao}")
    public Airport getByIcao(
            @PathVariable @Pattern(regexp = "[A-Za-z0-9]{4}", message = "ICAO code must be 4 letters or digits") String icao) {
        return airportService.getByIcao(icao);
    }
}
