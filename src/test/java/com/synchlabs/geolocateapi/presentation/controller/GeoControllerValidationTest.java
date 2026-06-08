package com.synchlabs.geolocateapi.presentation.controller;

import com.synchlabs.geolocateapi.application.port.in.GeoQueryUseCase;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Input validation tests for {@link GeoController}.
 *
 * Verifies that constraint violations on path variables and query parameters
 * are rejected with HTTP 400 before reaching the application layer.
 *
 * Type: Controller slice test (MockMvc).
 */
@WebMvcTest(controllers = GeoController.class)
class GeoControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GeoQueryUseCase service;

    @MockBean
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        when(rateLimitService.resolveClientId(any())).thenReturn("test-client");
        when(rateLimitService.resolveBucket(eq("test-client"), any(RateLimitTier.class)))
                .thenAnswer(inv -> fullBucket(((RateLimitTier) inv.getArgument(1)).getCapacity()));
    }

    // ========= COORDINATES VALIDATION =========

    @Test
    void shouldReturn400WhenLatitudeExceedsMaximum() throws Exception {
        mockMvc.perform(get("/api/v1/geo/coordinates?lat=999&lon=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturn400WhenLatitudeBelowMinimum() throws Exception {
        mockMvc.perform(get("/api/v1/geo/coordinates?lat=-999&lon=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturn400WhenLongitudeExceedsMaximum() throws Exception {
        mockMvc.perform(get("/api/v1/geo/coordinates?lat=0&lon=999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturn400WhenLongitudeBelowMinimum() throws Exception {
        mockMvc.perform(get("/api/v1/geo/coordinates?lat=0&lon=-999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    // ========= CITY VALIDATION =========

    @Test
    void shouldReturn400WhenCityIsBlank() throws Exception {
        // use template form so MockMvc encodes the space correctly to %20
        mockMvc.perform(get("/api/v1/geo/city/{city}", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturn400WhenCityExceedsMaxLength() throws Exception {
        var longCity = "A".repeat(101);

        mockMvc.perform(get("/api/v1/geo/city/" + longCity))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    private Bucket fullBucket(long capacity) {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(capacity, Duration.ofMinutes(1))
                        .build())
                .build();
    }
}
