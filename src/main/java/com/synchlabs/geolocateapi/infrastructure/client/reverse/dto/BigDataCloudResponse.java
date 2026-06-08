package com.synchlabs.geolocateapi.infrastructure.client.reverse.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * DTO representing the JSON structure returned by the BigDataCloud reverse geocoding API.
 *
 * This model reflects the provider's response format exactly and
 * must not leak into the domain or presentation layers.
 *
 * Only infrastructure adapters should use this class.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BigDataCloudResponse(
        String city,
        String principalSubdivision,
        String countryName,
        double latitude,
        double longitude
) {}
