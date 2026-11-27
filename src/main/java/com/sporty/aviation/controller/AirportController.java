package com.sporty.aviation.controller;

import com.sporty.aviation.model.Airport;
import com.sporty.aviation.service.AirportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/airports")
@Tag(name = "Airports", description = "Airport details by ICAO code")
public class AirportController {

    private final AirportService airportService;

    public AirportController(AirportService airportService) {
        this.airportService = airportService;
    }

    @GetMapping("/{icao}")
    @Operation(
            summary = "Get an airport by ICAO code",
            description =
                    "Returns the airport's codes, name, location and elevation. The ICAO code is case-insensitive.")
    @ApiResponse(responseCode = "200", description = "Airport found")
    @ApiResponse(
            responseCode = "400",
            description = "ICAO code is not 4 letters or digits",
            content =
                    @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "404",
            description = "No airport with this ICAO code",
            content =
                    @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "502",
            description = "The airport data provider rejected the request",
            content =
                    @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "503",
            description = "The airport data provider is temporarily unavailable; try again later",
            content =
                    @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)))
    public Airport getByIcao(
            @Parameter(description = "4-character ICAO airport code", example = "KJFK")
                    @PathVariable
                    @Pattern(regexp = "[A-Za-z0-9]{4}", message = "ICAO code must be 4 letters or digits") String icao) {
        return airportService.getByIcao(icao);
    }
}
