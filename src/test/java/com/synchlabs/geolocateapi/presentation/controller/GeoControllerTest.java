package com.synchlabs.geolocateapi.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.synchlabs.geolocateapi.application.exception.ExternalServiceException;
import com.synchlabs.geolocateapi.application.port.in.GeoQueryUseCase;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import com.synchlabs.geolocateapi.presentation.ratelimit.RateLimitService;
import com.synchlabs.geolocateapi.presentation.ratelimit.RateLimitTier;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MockMvc-based test for {@link GeoController}.
 *
 * Validates:
 * - request routing and HTTP endpoints
 * - input validation behavior
 * - correct HTTP response formatting
 * - error handling at the presentation layer
 * - rate limiting headers and 429 responses
 *
 * The application layer and rate limit service are mocked to isolate controller logic.
 *
 * Type: Controller Test (MockMvc).
 */
@WebMvcTest(controllers = GeoController.class)
class GeoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GeoQueryUseCase service;

    @MockBean
    private RateLimitService rateLimitService;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        when(rateLimitService.resolveClientId(any())).thenReturn("test-client");
        when(rateLimitService.resolveBucket(eq("test-client"), any(RateLimitTier.class)))
                .thenAnswer(inv -> fullBucket(((RateLimitTier) inv.getArgument(1)).getCapacity()));
    }

    private GeoLocationData dummy() {
        return new GeoLocationData(
                38.7,
                -9.1,
                "Portugal",
                "Lisbon",
                "Lisbon District",
                "Europe/Lisbon",
                "ISP",
                "8.8.8.8",
                "test"
        );
    }

    private Bucket fullBucket(long capacity) {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(capacity, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    private Bucket exhaustedBucket(long capacity) {
        var bucket = Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(capacity, Duration.ofHours(1))
                        .build())
                .build();
        bucket.tryConsume(capacity);
        return bucket;
    }

    // ========= IP LOOKUP =========

    @Test
    void shouldReturnGeoDataByIp() throws Exception {
        when(service.findByIp("8.8.8.8")).thenReturn(dummy());

        mockMvc.perform(get("/api/v1/geo/ip/8.8.8.8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Lisbon"))
                .andExpect(jsonPath("$.country").value("Portugal"))
                .andExpect(jsonPath("$.latitude").value(38.7));
    }

    @Test
    void shouldRejectInvalidIp() throws Exception {
        mockMvc.perform(get("/api/v1/geo/ip/999.999.999.999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldHandleProviderErrorForIp() throws Exception {
        when(service.findByIp("8.8.4.4"))
                .thenThrow(new ExternalServiceException("upstream failure"));

        mockMvc.perform(get("/api/v1/geo/ip/8.8.4.4"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Bad Gateway"))
                .andExpect(jsonPath("$.message").value("upstream failure"));
    }

    // ========= CITY LOOKUP =========

    @Test
    void shouldReturnGeoDataByCity() throws Exception {
        when(service.findByCity("Lisbon")).thenReturn(dummy());

        mockMvc.perform(get("/api/v1/geo/city/Lisbon"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Lisbon"))
                .andExpect(jsonPath("$.country").value("Portugal"));
    }

    @Test
    void shouldHandleCityProviderError() throws Exception {
        when(service.findByCity("Nowhere"))
                .thenThrow(new ExternalServiceException("City not found"));

        mockMvc.perform(get("/api/v1/geo/city/Nowhere"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("City not found"));
    }

    // ========= COORDINATES LOOKUP =========

    @Test
    void shouldReturnGeoDataByCoordinates() throws Exception {
        when(service.findByCoordinates(10.0, 20.0)).thenReturn(dummy());

        mockMvc.perform(get("/api/v1/geo/coordinates?lat=10.0&lon=20.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Lisbon"))
                .andExpect(jsonPath("$.latitude").value(38.7));
    }

    @Test
    void shouldHandleProviderErrorForCoordinates() throws Exception {
        when(service.findByCoordinates(1, 2))
                .thenThrow(new ExternalServiceException("Coords provider failure"));

        mockMvc.perform(get("/api/v1/geo/coordinates?lat=1&lon=2"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Coords provider failure"));
    }

    // ========= RATE LIMITING =========

    @Test
    void shouldIncludeRateLimitHeadersOnIpLookup() throws Exception {
        when(service.findByIp("8.8.8.8")).thenReturn(dummy());

        mockMvc.perform(get("/api/v1/geo/ip/8.8.8.8"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "30"))
                .andExpect(header().exists("X-RateLimit-Remaining"));
    }

    @Test
    void shouldIncludeRateLimitHeadersOnCityLookup() throws Exception {
        when(service.findByCity("Lisbon")).thenReturn(dummy());

        mockMvc.perform(get("/api/v1/geo/city/Lisbon"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "60"))
                .andExpect(header().exists("X-RateLimit-Remaining"));
    }

    @Test
    void shouldIncludeRateLimitHeadersOnCoordinatesLookup() throws Exception {
        when(service.findByCoordinates(10.0, 20.0)).thenReturn(dummy());

        mockMvc.perform(get("/api/v1/geo/coordinates?lat=10.0&lon=20.0"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "60"))
                .andExpect(header().exists("X-RateLimit-Remaining"));
    }

    @Test
    void shouldReturn429WhenRateLimitExceeded() throws Exception {
        when(rateLimitService.resolveBucket(eq("test-client"), any(RateLimitTier.class)))
                .thenReturn(exhaustedBucket(30));

        mockMvc.perform(get("/api/v1/geo/ip/8.8.8.8"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}
