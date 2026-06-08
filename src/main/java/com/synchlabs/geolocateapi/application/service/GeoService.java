package com.synchlabs.geolocateapi.application.service;

import com.synchlabs.geolocateapi.application.cache.CacheHitContext;
import com.synchlabs.geolocateapi.application.port.in.GeoQueryUseCase;
import com.synchlabs.geolocateapi.application.port.out.GeoProviderPort;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

/**
 * Application service responsible for orchestrating geolocation operations.
 *
 * Delegates provider-specific logic to implementations of {@link GeoProviderPort}.
 * Manages cache lookups manually via {@link CacheManager} to allow explicit
 * hit/miss signalling through {@link CacheHitContext}.
 *
 * Cache keys:
 * - IP:          the raw IP string
 * - City:        city name lowercased and trimmed
 * - Coordinates: lat and lon each rounded to 4 decimal places (~11 m precision)
 */
@Service
public class GeoService implements GeoQueryUseCase {

    private final GeoProviderPort geoProviderPort;
    private final CacheManager cacheManager;

    public GeoService(GeoProviderPort geoProviderPort, CacheManager cacheManager) {
        this.geoProviderPort = geoProviderPort;
        this.cacheManager = cacheManager;
    }

    @Override
    public GeoLocationData findByIp(String ip) {
        var cache = cacheManager.getCache("geo-ip");
        var cached = cache.get(ip, GeoLocationData.class);
        if (cached != null) {
            CacheHitContext.markHit();
            return cached;
        }
        CacheHitContext.markMiss();
        var result = geoProviderPort.findByIp(ip);
        cache.put(ip, result);
        return result;
    }

    @Override
    public GeoLocationData findByCity(String city) {
        var key = city.toLowerCase().trim();
        var cache = cacheManager.getCache("geo-city");
        var cached = cache.get(key, GeoLocationData.class);
        if (cached != null) {
            CacheHitContext.markHit();
            return cached;
        }
        CacheHitContext.markMiss();
        var result = geoProviderPort.findByCity(city);
        cache.put(key, result);
        return result;
    }

    @Override
    public GeoLocationData findByCoordinates(double lat, double lon) {
        var key = Math.round(lat * 10000) + "," + Math.round(lon * 10000);
        var cache = cacheManager.getCache("geo-coordinates");
        var cached = cache.get(key, GeoLocationData.class);
        if (cached != null) {
            CacheHitContext.markHit();
            return cached;
        }
        CacheHitContext.markMiss();
        var result = geoProviderPort.findByCoordinates(lat, lon);
        cache.put(key, result);
        return result;
    }
}
