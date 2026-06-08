package com.synchlabs.geolocateapi.infrastructure.adapters;

import com.synchlabs.geolocateapi.application.exception.ExternalServiceException;
import com.synchlabs.geolocateapi.application.port.out.GeoProviderPort;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import com.synchlabs.geolocateapi.infrastructure.client.ip.IpGeoClient;
import com.synchlabs.geolocateapi.infrastructure.client.ip.IpInfoFallbackClient;
import com.synchlabs.geolocateapi.infrastructure.client.reverse.BigDataCloudFallbackClient;
import com.synchlabs.geolocateapi.infrastructure.client.reverse.ReverseGeoClient;
import com.synchlabs.geolocateapi.infrastructure.client.search.CitySearchClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Composite adapter implementing {@link GeoProviderPort} by delegating
 * geolocation operations to specific provider clients with fallback chains.
 *
 * This adapter acts as the bridge between the application layer and
 * the different external provider adapters.
 *
 * Responsibilities:
 * - Coordinate IP, reverse geocoding and city-search providers.
 * - Activate fallback providers when primary providers fail.
 * - Map external DTOs into the domain {@link GeoLocationData}.
 * - Encapsulate all provider-specific logic behind the hexagonal port.
 *
 * This class ensures that adding or replacing providers does not
 * affect the application or domain layers.
 */
@Slf4j
@Component
public class GeoProviderCompositeAdapter implements GeoProviderPort {

    private final IpGeoClient ipGeoClient;
    private final IpInfoFallbackClient ipInfoFallbackClient;
    private final ReverseGeoClient reverseGeoClient;
    private final BigDataCloudFallbackClient bigDataCloudFallbackClient;
    private final CitySearchClient citySearchClient;

    public GeoProviderCompositeAdapter(
            IpGeoClient ipGeoClient,
            IpInfoFallbackClient ipInfoFallbackClient,
            ReverseGeoClient reverseGeoClient,
            BigDataCloudFallbackClient bigDataCloudFallbackClient,
            CitySearchClient citySearchClient
    ) {
        this.ipGeoClient = ipGeoClient;
        this.ipInfoFallbackClient = ipInfoFallbackClient;
        this.reverseGeoClient = reverseGeoClient;
        this.bigDataCloudFallbackClient = bigDataCloudFallbackClient;
        this.citySearchClient = citySearchClient;
    }

    @Override
    public GeoLocationData findByIp(String ip) {
        try {
            return ipGeoClient.findByIp(ip);
        } catch (ExternalServiceException ex) {
            log.warn("Primary provider failed for IP: {}, trying fallback", ip);
        }

        try {
            return ipInfoFallbackClient.findByIp(ip);
        } catch (ExternalServiceException ex) {
            log.error("All providers failed for IP: {}", ip);
            throw new ExternalServiceException("All providers failed for IP: " + ip);
        }
    }

    @Override
    public GeoLocationData findByCoordinates(double lat, double lon) {
        try {
            return reverseGeoClient.findByCoordinates(lat, lon);
        } catch (ExternalServiceException ex) {
            log.warn("Primary provider failed for coordinates: {}, {}, trying fallback", lat, lon);
        }

        try {
            return bigDataCloudFallbackClient.findByCoordinates(lat, lon);
        } catch (ExternalServiceException ex) {
            log.error("All providers failed for coordinates: {}, {}", lat, lon);
            throw new ExternalServiceException("All providers failed for coordinates: " + lat + ", " + lon);
        }
    }

    @Override
    public GeoLocationData findByCity(String city) {
        try {
            return citySearchClient.findByCity(city);
        } catch (ExternalServiceException ex) {
            log.error("Provider failed for city: {}, no fallback available", city);
            throw new ExternalServiceException("Provider failed for city: " + city);
        }
    }
}
