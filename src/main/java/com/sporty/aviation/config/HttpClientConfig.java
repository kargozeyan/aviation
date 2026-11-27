package com.sporty.aviation.config;

import com.sporty.aviation.provider.aviationweather.AviationWeatherClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration
@ImportHttpServices(group = "aviation-weather", types = AviationWeatherClient.class)
public class HttpClientConfig {}
