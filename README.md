# Aviation API

A Spring Boot service that looks up airport details by ICAO code, backed by the
[aviationweather.gov](https://aviationweather.gov/data/api/) airport API, with Redis caching and
Resilience4j retries, circuit breaker and rate limiting.

```
GET /v1/airports/{icao}
```

## Setup and run

**Requirements:** JDK 25 and Docker.

1. Start Redis and the monitoring stack:

   ```bash
   docker compose up -d
   ```

2. Start the application:

   ```bash
   ./gradlew bootRun
   ```

3. Try it:

   ```bash
   curl http://localhost:8080/v1/airports/KJFK
   ```

| What                           | URL                                       |
|--------------------------------|-------------------------------------------|
| API                            | http://localhost:8080/v1/airports/{icao}  |
| Swagger UI                     | http://localhost:8080/swagger-ui.html     |
| Health                         | http://localhost:8080/actuator/health     |
| Prometheus metrics             | http://localhost:8080/actuator/prometheus |
| Prometheus                     | http://localhost:9090                     |
| Grafana (dashboard "Aviation") | http://localhost:3000                     |

Only Redis is needed to run the API; Prometheus, Loki and Grafana are optional. Without Loki running,
the application still works but prints errors while trying to ship logs.

## Running tests

```bash
./gradlew test
```

## Assumptions

- ICAO codes are assumed to be exactly 4 alphanumeric characters (letters or digits); anything else is
  rejected with a 400. Lookups are case-insensitive: codes are upper-cased before calling the provider and
  before caching.
- aviationweather.gov is the only data source. It can return more than one airport for a query, so only an
  exact ICAO match counts; an empty response (HTTP 204) means the airport doesn't exist.
- Airport data changes rarely, so serving data up to 24 hours old is acceptable.
- Fields are passed through as the provider returns them; elevation is in metres. The provider's `state`
  is exposed as `region`, since it isn't a US state outside the US.
- aviationweather.gov is a free public API, so the service limits itself to 100 calls per minute to it.
  The limit is per instance: N running instances can make up to N × 100 calls a minute. A shared limit
  across instances would need a Redis-backed rate limiter.
- The monitoring stack is for local use: Grafana allows anonymous admin access and nothing is
  authenticated.

## Architecture decisions

### Request flow

```
AirportController ─► AirportService ─► AirportGateway (interface)
                                              │
                         provider/aviationweather
                         AviationWeatherGateway   @Cacheable        (Redis)
                           ├─ AviationWeatherFetcher  @Retry @CircuitBreaker @RateLimiter
                           │    └─ AviationWeatherClient (HTTP interface) ─► aviationweather.gov
                           └─ AviationWeatherMapper   provider format ─► Airport
```

- **Controller** validates input (`@Pattern` on the ICAO code) and documents the API.
- **Service** holds the business rules: normalising the code and turning "no airport" into a 404.
- **`AirportGateway`** is the boundary between the service and data providers. The service doesn't know which
  provider answers, how it's cached or how it's protected.

### Package per provider

Everything specific to aviationweather.gov lives in `provider/aviationweather`: its HTTP client, response
format (`AviationWeatherAirport`), fetcher, mapper and gateway. The interface they implement,
`AirportGateway`, sits one level up in `provider`.

- A new provider is a new sibling package; nothing shared has to change.
- Each provider decides for itself whether it needs caching, which resilience settings it uses, and how it
  handles quirks of its API (for example, exact-match filtering here).
- The fetcher, mapper and gateway are package-private: the rest of the application can only reach the
  provider through `AirportGateway`.

### Why the gateway, fetcher and mapper are separate classes

The split exists mainly to control the **order** of caching and resilience.

Spring applies `@Cacheable` and the Resilience4j annotations through proxies. If they were on the same
method, Spring's cache interceptor would run *inside* the Resilience4j aspects (it has the lowest priority by
default). A cache hit would then still pass through the rate limiter and circuit breaker: it would use up a
rate-limit permit, and could even be rejected while the breaker is open, although the answer is in Redis.

Putting them on different beans makes the order a matter of who calls whom:

- **`AviationWeatherGateway`** (`@Cacheable`) is called first. A cache hit returns immediately and never
  reaches the fetcher.
- **`AviationWeatherFetcher`** (`@Retry`, `@CircuitBreaker`, `@RateLimiter`) only runs on a cache miss, so
  only real calls to aviationweather.gov are retried, counted by the breaker and rate-limited.
- **`AviationWeatherMapper`** converts the provider's format into the application's `Airport` model.

### Why `@Cacheable` is on the gateway (and not the service or the fetcher)

- **Not on the fetcher:** the cache would run inside the resilience aspects (see above), and it would store
  the provider's raw format instead of the application's model.
- **Not on the service:** the cache would be shared by all providers and the service would have to know
  about caching. On the gateway, each provider decides whether to cache at all, and with which settings.
- **On the gateway:** it caches the final `Airport`, after mapping, which is exactly what the service asks for.

### Caching

- **Redis** rather than an in-memory cache, so cached data is shared between application instances and
  survives restarts.
- **One cache per provider** (`aviation-weather-airports`). A future provider gets its own cache name, so its
  entries and TTLs never mix with another provider's. Shared defaults (TTL rules, JSON serialisation) are
  defined once in `CacheConfig` and apply to every cache; a provider that needs different TTLs can override
  them for its own cache only.
- **Found airports are kept for 24 hours**, because airport data rarely changes.
- **Unknown codes are cached too, for 10 minutes** ("negative caching"). Repeated lookups of a code that
  doesn't exist don't hit the provider every time, while a newly added airport still appears after 10 minutes.
  This works because the gateway returns `Optional<Airport>`: Spring caches an empty `Optional` as `null`, and
  the TTL function gives `null` values the shorter TTL.
- **Failures are never cached.** If the provider is down the exception propagates, so the next request tries
  again.
- **Values are stored as JSON** rather than Java serialisation, so they are readable in Redis and don't
  depend on Java class compatibility.
- **Redis failures don't fail requests.** `LoggingCacheErrorHandler` logs cache errors and the request carries on
  without the cache.

### Resilience (Resilience4j)

| Pattern         | Settings                                                                                                               | Why                                                                                                                                                  |
|-----------------|------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------|
| Timeouts        | 2 s connect, 2 s read                                                                                                  | A slow provider must not hold requests indefinitely.                                                                                                 |
| Retry           | 3 attempts, backoff 500 ms then 1 s                                                                                    | Only for connection problems, timeouts and provider 5xx. A 4xx is not retried: the same request would fail again.                                    |
| Circuit breaker | Opens at ≥ 50 % failures over the last 10 calls; after 30 s moves to half-open by itself and lets 5 test calls through | Stops sending traffic to a provider that is down and fails fast instead. 400/404 and our own rate-limit rejections don't count as provider failures. |
| Rate limiter    | 100 calls per minute per instance; no waiting for a permit (`timeout-duration: 0`)                                     | Protects a free public API from bursts. Following the limits described in their documentation. When the limit is reached, requests fail fast with a 503 instead of waiting. |

They are nested as **Retry ( CircuitBreaker ( RateLimiter ( call ) ) )**, which is Resilience4j's default
order. Every retry attempt therefore goes through the breaker and the rate limiter, and is counted by both.
An integration test checks this order.

### Observability

- **Logs** go to the console and to Loki (`logback-spring.xml`). Log lines written while handling a request
  carry its `traceId`, so all lines from one request can be found together.
- **Metrics** are exposed for Prometheus at `/actuator/prometheus`: HTTP, cache, Resilience4j and JVM metrics,
  latency percentiles, and one custom metric, `aviationweather_responses_total{result=found|empty|no_match}`.
- **Grafana** is provisioned with the Prometheus and Loki datasources and an "Aviation" dashboard.

### Other choices

- **HTTP interface client** (`@ImportHttpServices`): the provider API is declared as a Java interface, and
  its base URL and timeouts are configured in `application.yml`.
- **Virtual threads** are enabled, so blocking calls to the provider don't tie up platform threads.

## Error handling

All errors are returned as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details
(`application/problem+json`) by `GlobalExceptionHandler`:

```json
{
  "title": "Not Found",
  "status": 404,
  "detail": "Airport ZZZZ was not found"
}
```

| Status                    | When                                                                                                                                                                         |
|---------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 400 Bad Request           | The ICAO code is not 4 letters or digits.                                                                                                                                    |
| 404 Not Found             | The provider has no airport with this code (cached for 10 minutes).                                                                                                          |
| 502 Bad Gateway           | The provider rejected our request with a 4xx (other than 429). This points to a problem with our request, so it is not retried and is logged as an error.                    |
| 503 Service Unavailable   | The provider can't be used right now: timeouts, 5xx after all retries, circuit breaker open, rate limit reached, or a 429 from the provider. The client can try again later. |
| 500 Internal Server Error | Anything unexpected. The response only says "Unexpected error"; details are logged with the stack trace and never returned to the client.                                    |

Spring's own errors, such as an unknown path (404) or an unsupported method (405), use the same format.

Provider failures are translated in one place, the fetcher's fallback method: 4xx responses (except 429) are
rethrown and become 502, and everything else becomes `AirportDataProviderUnavailableException` (503).

## AI-generated code

The core service (endpoint, provider client, gateway, caching and resilience setup) was written by the author.
AI (Claude Code) was used to:

- Define test cases and write the unit and integration tests.
- Create the Grafana dashboard and its graphs, and wire it into Grafana.
- Set up parts of the observability stack: log shipping to Loki, Prometheus metrics and the custom metric.
- Write the Swagger documentation annotations.
- Review the overall project and suggest improvements (package structure, access modifiers, error handling).
- Draft this README.
