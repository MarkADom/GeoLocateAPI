package com.synchlabs.geolocateapi.infrastructure.client.ip.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * DTO representing the JSON structure returned by ipinfo.io.
 *
 * This model reflects the provider's response format exactly and
 * must not leak into the domain or presentation layers.
 *
 * Only infrastructure adapters should use this class.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record IpInfoResponse(
        String ip,
        String city,
        String region,
        String country,
        String loc,
        String org
) {}
