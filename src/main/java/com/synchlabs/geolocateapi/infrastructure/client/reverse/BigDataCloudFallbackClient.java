package com.synchlabs.geolocateapi.infrastructure.client.reverse;

import com.synchlabs.geolocateapi.application.exception.ExternalServiceException;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import com.synchlabs.geolocateapi.infrastructure.client.reverse.dto.BigDataCloudResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Fallback infrastructure adapter for reverse geocoding operations (lat/lon → city).
 *
 * Communicates with the BigDataCloud reverse geocoding API and parses
 * its response into {@link BigDataCloudResponse}.
 *
 * This adapter isolates provider-specific HTTP communication and ensures
 * that no external API details affect the rest of the system.
 */
@Slf4j
@Component
public class BigDataCloudFallbackClient {

    private final RestTemplate restTemplate;
    private final String reverseUrl;

    public BigDataCloudFallbackClient(
            RestTemplate restTemplate,
            @Value("${external.providers.bigdatacloud.reverse-url}") String reverseUrl
    ) {
        this.restTemplate = restTemplate;
        this.reverseUrl = reverseUrl;
    }

    public GeoLocationData findByCoordinates(double lat, double lon) {

        long start = System.currentTimeMillis();

        var url = UriComponentsBuilder.fromHttpUrl(reverseUrl)
                .queryParam("latitude", lat)
                .queryParam("longitude", lon)
                .queryParam("localityLanguage", "en")
                .toUriString();

        log.info("Calling BigDataCloud reverse fallback provider for {}, {}", lat, lon);

        BigDataCloudResponse response;

        try {
            var headers = new HttpHeaders();
            headers.set(HttpHeaders.USER_AGENT, "GeoLocateAPI/1.0");
            headers.set(HttpHeaders.ACCEPT, "application/json");

            var entity = new HttpEntity<Void>(headers);

            var result = restTemplate.exchange(url, HttpMethod.GET, entity, BigDataCloudResponse.class);
            response = result.getBody();

        } catch (Exception ex) {
            log.error("HTTP error calling BigDataCloud for {}, {}: {}", lat, lon, ex.getMessage(), ex);
            throw new ExternalServiceException(
                    "Failed to call reverse geocoding fallback provider (BigDataCloud) for coordinates: "
                            + lat + ", " + lon,
                    ex
            );
        }

        long duration = System.currentTimeMillis() - start;
        log.info("BigDataCloud responded in {} ms for {}, {}", duration, lat, lon);

        if (response == null) {
            log.error("BigDataCloud returned null body for {}, {}", lat, lon);
            throw new ExternalServiceException(
                    "Null response body from BigDataCloud for coordinates: " + lat + ", " + lon
            );
        }

        return new GeoLocationData(
                response.latitude(),
                response.longitude(),
                response.countryName(),
                response.city(),
                response.principalSubdivision(),
                null,
                null,
                null,
                "bigdatacloud-reverse"
        );
    }
}
