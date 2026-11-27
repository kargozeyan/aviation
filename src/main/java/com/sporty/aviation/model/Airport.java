package com.sporty.aviation.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Airport details")
public record Airport(
        @Schema(description = "ICAO airport code", example = "KJFK")
        String icao,

        @Schema(description = "IATA airport code, if the airport has one", example = "JFK")
        String iata,

        @Schema(description = "Airport name", example = "NEW YORK/JOHN F KENNEDY INTL")
        String name,

        @Schema(description = "State or region code", example = "NY")
        String region,

        @Schema(description = "Two-letter country code", example = "US")
        String country,

        @Schema(description = "Latitude in decimal degrees", example = "40.6399")
        Double latitude,

        @Schema(description = "Longitude in decimal degrees", example = "-73.7787")
        Double longitude,

        @Schema(description = "Elevation above sea level, in metres", example = "4")
        Integer elevation) {}
