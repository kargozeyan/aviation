package com.sporty.aviation.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import com.sporty.aviation.model.Airport;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

class CacheConfigTest {

    private static final Airport KJFK =
            new Airport("KJFK", "JFK", "NEW YORK/JOHN F KENNEDY INTL", "NY", "US", 40.6399, -73.7787, 4);

    private final CacheConfig cacheConfig = new CacheConfig();

    @Test
    void shouldKeepFoundAirportFor24Hours() {
        // given
        RedisCacheConfiguration configuration = cacheConfig.cacheConfiguration();

        // when
        Duration timeToLive = configuration.getTtlFunction().getTimeToLive("KJFK", KJFK);

        // then
        assertThat(timeToLive).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void shouldKeepMissingAirportFor10Minutes() {
        // given
        RedisCacheConfiguration configuration = cacheConfig.cacheConfiguration();

        // when
        Duration timeToLive = configuration.getTtlFunction().getTimeToLive("ZZZZ", null);

        // then
        assertThat(timeToLive).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void shouldStoreAirportAsJsonAndReadItBack() {
        // given
        SerializationPair<Object> values = cacheConfig.cacheConfiguration().getValueSerializationPair();

        // when
        ByteBuffer stored = values.write(KJFK);
        String json = StandardCharsets.UTF_8.decode(stored.duplicate()).toString();
        Object readBack = values.read(stored);

        // then
        assertThat(json).contains("\"icao\":\"KJFK\"");
        assertThat(readBack).isEqualTo(KJFK);
    }

    @Test
    void shouldLogCacheErrorsInsteadOfFailingTheRequest() {
        // given
        CacheErrorHandler errorHandler = cacheConfig.errorHandler();
        Cache cache = mock(Cache.class);
        RuntimeException redisDown = new RuntimeException("Redis is down");

        // when / then
        assertThatCode(() -> errorHandler.handleCacheGetError(redisDown, cache, "KJFK"))
                .doesNotThrowAnyException();
        assertThatCode(() -> errorHandler.handleCachePutError(redisDown, cache, "KJFK", KJFK))
                .doesNotThrowAnyException();
    }
}
