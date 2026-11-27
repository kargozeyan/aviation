package com.sporty.aviation.provider.aviationweather;

import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

public interface AviationWeatherClient {

    @GetExchange("/data/airport?format=json")
    List<AviationWeatherAirport> fetchAirports(@RequestParam String ids);
}
