package com.synchlabs.geolocateapi.presentation.controller;

import com.synchlabs.geolocateapi.application.dto.GeoLocationResponse;
import com.synchlabs.geolocateapi.application.port.in.GeoQueryUseCase;
import com.synchlabs.geolocateapi.presentation.ratelimit.RateLimit;
import com.synchlabs.geolocateapi.presentation.ratelimit.RateLimitTier;
import com.synchlabs.geolocateapi.presentation.validation.ValidIp;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;

/**
 * REST controller exposing geolocation endpoints (IP lookup, reverse geocoding and city search).
 * <p>
 * Responsibilities:
 * - Handle HTTP requests and map them to application-level inputs.
 * - Validate incoming data before delegating to {@link GeoQueryUseCase}.
 * - Convert domain/application responses into presentation-layer DTOs.
 * <p>
 * This class contains no business or provider logic.
 * It strictly handles transport concerns (HTTP, routing, serialization).
 */
@Validated
@RestController
@RequestMapping("/api/v1/geo")
public class GeoController {

    private final GeoQueryUseCase geoUseCase;

    public GeoController(GeoQueryUseCase geoUseCase) {
        this.geoUseCase = geoUseCase;
    }

    @RateLimit(tier = RateLimitTier.IP_LOOKUP)
    @GetMapping("/ip/{ip}")
    public ResponseEntity<GeoLocationResponse> getByIp(
            @ValidIp
            @PathVariable String ip
    ) {
        var result = GeoLocationResponse.from(geoUseCase.findByIp(ip));
        return ResponseEntity.ok(result);
    }

    @RateLimit(tier = RateLimitTier.GEO_SEARCH)
    @GetMapping("/city/{city}")
    public ResponseEntity<GeoLocationResponse> getByCity(
            @PathVariable @NotBlank @Size(min = 1, max = 100) String city
    ) {
        var result = GeoLocationResponse.from(geoUseCase.findByCity(city));
        return ResponseEntity.ok(result);
    }

    @RateLimit(tier = RateLimitTier.GEO_SEARCH)
    @GetMapping("/coordinates")
    public ResponseEntity<GeoLocationResponse> getByCoordinates(
            @RequestParam @Min(-90) @Max(90) double lat,
            @RequestParam @Min(-180) @Max(180) double lon
    ) {
        var result = GeoLocationResponse.from(geoUseCase.findByCoordinates(lat, lon));
        return ResponseEntity.ok(result);
    }
}
