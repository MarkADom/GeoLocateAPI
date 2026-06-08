package com.synchlabs.geolocateapi.infrastructure.client.ip;

import com.synchlabs.geolocateapi.application.exception.ExternalServiceException;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import com.synchlabs.geolocateapi.infrastructure.client.ip.dto.IpInfoResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Fallback infrastructure adapter for IP-based geolocation lookups.
 *
 * Calls the external ipinfo.io service and converts the raw HTTP response
 * into the provider-specific DTO {@link IpInfoResponse}.
 *
 * Responsibilities:
 * - Perform HTTP requests to the external provider.
 * - Handle provider-specific error formats.
 * - Map provider output into the domain model {@link GeoLocationData}.
 *
 * This class must contain *only* provider-specific logic and no domain rules.
 */
@Slf4j
@Component
public class IpInfoFallbackClient {

    private final RestTemplate restTemplate;
    private final String ipInfoUrl;

    public IpInfoFallbackClient(
            RestTemplate restTemplate,
            @Value("${external.providers.ipinfo.url}") String ipInfoUrl
    ) {
        this.restTemplate = restTemplate;
        this.ipInfoUrl = ipInfoUrl;
    }

    public GeoLocationData findByIp(String ip) {

        long start = System.currentTimeMillis();
        var url = ipInfoUrl + "/" + ip + "/json";

        log.info("Calling IP fallback provider [ipinfo.io] for {}", ip);

        IpInfoResponse response;

        try {
            var headers = new HttpHeaders();
            headers.set(HttpHeaders.USER_AGENT, "GeoLocateAPI/1.0");
            headers.set(HttpHeaders.ACCEPT, "application/json");

            var entity = new HttpEntity<Void>(headers);

            var result = restTemplate.exchange(url, HttpMethod.GET, entity, IpInfoResponse.class);
            response = result.getBody();

        } catch (Exception ex) {
            log.error("HTTP error calling ipinfo.io for {}: {}", ip, ex.getMessage(), ex);
            throw new ExternalServiceException("Failed to fetch geolocation for IP: " + ip, ex);
        }

        long duration = System.currentTimeMillis() - start;
        log.info("ipinfo.io responded in {} ms for {}", duration, ip);

        if (response == null) {
            log.error("ipinfo.io returned null body for {}", ip);
            throw new ExternalServiceException("Null response body from ipinfo.io for IP: " + ip);
        }

        double lat = 0.0;
        double lon = 0.0;

        if (response.loc() != null && !response.loc().isBlank()) {
            var parts = response.loc().split(",");
            if (parts.length == 2) {
                lat = safeDouble(parts[0].trim(), ip);
                lon = safeDouble(parts[1].trim(), ip);
            }
        }

        return new GeoLocationData(
                lat,
                lon,
                response.country(),
                response.city(),
                response.region(),
                null,
                response.org(),
                response.ip(),
                "ipinfo"
        );
    }

    private double safeDouble(String value, String ip) {
        try {
            return value == null ? 0.0 : Double.parseDouble(value);
        } catch (NumberFormatException ex) {
            log.warn("Invalid numeric value '{}' in loc field from ipinfo.io for {}", value, ip);
            return 0.0;
        }
    }
}
