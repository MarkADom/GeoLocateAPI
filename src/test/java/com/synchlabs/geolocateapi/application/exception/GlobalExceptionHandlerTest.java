package com.synchlabs.geolocateapi.application.exception;

import com.synchlabs.geolocateapi.application.port.in.GeoQueryUseCase;
import com.synchlabs.geolocateapi.presentation.controller.GeoController;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests for {@link GlobalExceptionHandler}.
 *
 * Verifies that:
 * - Unexpected exceptions never expose internal details in the response body
 * - 500 responses always return a safe, generic message
 * - 502 responses return the provider error message
 *
 * Type: Controller slice test (MockMvc).
 */
@WebMvcTest(controllers = GeoController.class)
class GlobalExceptionHandlerTest {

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

    @Test
    void shouldReturn500ForUnexpectedException() throws Exception {
        when(service.findByIp("1.1.1.1")).thenThrow(new RuntimeException("secret internal detail"));

        mockMvc.perform(get("/api/v1/geo/ip/1.1.1.1"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void shouldNotExposeInternalMessageIn500Response() throws Exception {
        when(service.findByIp("1.1.1.1")).thenThrow(new RuntimeException("secret internal detail"));

        mockMvc.perform(get("/api/v1/geo/ip/1.1.1.1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message", not(containsString("secret internal detail"))));
    }

    @Test
    void shouldReturnSafeMessageIn500Response() throws Exception {
        when(service.findByIp("1.1.1.1")).thenThrow(new RuntimeException("secret internal detail"));

        mockMvc.perform(get("/api/v1/geo/ip/1.1.1.1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred. Please try again later."));
    }

    @Test
    void shouldReturn502ForExternalServiceException() throws Exception {
        when(service.findByIp("8.8.8.8")).thenThrow(new ExternalServiceException("All providers failed for IP: 8.8.8.8"));

        mockMvc.perform(get("/api/v1/geo/ip/8.8.8.8"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Bad Gateway"))
                .andExpect(jsonPath("$.message").value("All providers failed for IP: 8.8.8.8"));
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
