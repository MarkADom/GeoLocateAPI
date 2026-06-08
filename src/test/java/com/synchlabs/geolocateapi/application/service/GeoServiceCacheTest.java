package com.synchlabs.geolocateapi.application.service;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.synchlabs.geolocateapi.application.cache.CacheHitContext;
import com.synchlabs.geolocateapi.application.port.out.GeoProviderPort;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Cache behaviour tests for {@link GeoService}.
 *
 * Uses real Caffeine caches to verify that:
 * - providers are called only once per unique key
 * - subsequent calls are served from cache without hitting the provider
 * - {@link CacheHitContext} is set correctly on hit and miss
 * - each endpoint uses an isolated cache (IP cache does not affect city cache)
 *
 * Type: Unit Test with real Caffeine caches and mocked provider port.
 */
class GeoServiceCacheTest {

    private GeoProviderPort provider;
    private GeoService service;

    @BeforeEach
    void setup() {
        provider = mock(GeoProviderPort.class);
        service = new GeoService(provider, buildCacheManager());
        CacheHitContext.markMiss();
    }

    // IP CACHE

    @Test
    void shouldCallProviderOnCacheMiss() {
        when(provider.findByIp("8.8.8.8")).thenReturn(dummy("ip-api"));

        service.findByIp("8.8.8.8");

        verify(provider, times(1)).findByIp("8.8.8.8");
        assertFalse(CacheHitContext.isHit());
    }

    @Test
    void shouldNotCallProviderAgainOnCacheHit() {
        when(provider.findByIp("8.8.8.8")).thenReturn(dummy("ip-api"));

        service.findByIp("8.8.8.8");
        service.findByIp("8.8.8.8");

        verify(provider, times(1)).findByIp("8.8.8.8");
    }

    @Test
    void shouldMarkHitOnSecondIpCall() {
        when(provider.findByIp("1.1.1.1")).thenReturn(dummy("ip-api"));

        service.findByIp("1.1.1.1");
        assertFalse(CacheHitContext.isHit());

        service.findByIp("1.1.1.1");
        assertTrue(CacheHitContext.isHit());
    }

    // CITY CACHE

    @Test
    void shouldNotCallProviderAgainOnCityHit() {
        when(provider.findByCity("Lisbon")).thenReturn(dummy("open-meteo-search"));

        service.findByCity("Lisbon");
        service.findByCity("Lisbon");

        verify(provider, times(1)).findByCity("Lisbon");
    }

    @Test
    void shouldTreatCityKeyAsCaseInsensitive() {
        when(provider.findByCity("Lisbon")).thenReturn(dummy("open-meteo-search"));
        when(provider.findByCity("lisbon")).thenReturn(dummy("open-meteo-search"));

        service.findByCity("Lisbon");
        service.findByCity("lisbon");

        // both normalise to "lisbon", provider called only once
        verify(provider, times(1)).findByCity(any());
    }

    // COORDINATES CACHE

    @Test
    void shouldNotCallProviderAgainOnCoordinatesHit() {
        when(provider.findByCoordinates(38.7, -9.1)).thenReturn(dummy("nominatim"));

        service.findByCoordinates(38.7, -9.1);
        service.findByCoordinates(38.7, -9.1);

        verify(provider, times(1)).findByCoordinates(38.7, -9.1);
    }

    @Test
    void shouldTreatNearbyCoordinatesAsSameKey() {
        when(provider.findByCoordinates(anyDouble(), anyDouble())).thenReturn(dummy("nominatim"));

        // 38.71234 and 38.712341 both round to 387123 at 4 decimal places — same cache key
        service.findByCoordinates(38.71234,  -9.13456);
        service.findByCoordinates(38.712341, -9.134561);

        verify(provider, times(1)).findByCoordinates(anyDouble(), anyDouble());
    }

    // CACHE ISOLATION

    @Test
    void shouldHaveSeparateCachesPerEndpoint() {
        when(provider.findByIp("8.8.8.8")).thenReturn(dummy("ip-api"));
        when(provider.findByCity("Lisbon")).thenReturn(dummy("open-meteo-search"));

        service.findByIp("8.8.8.8");
        service.findByIp("8.8.8.8");     // IP cache hit
        service.findByCity("Lisbon");
        service.findByCity("Lisbon");     // city cache hit

        verify(provider, times(1)).findByIp("8.8.8.8");
        verify(provider, times(1)).findByCity("Lisbon");
    }

    // HELPERS

    private GeoLocationData dummy(String provider) {
        return new GeoLocationData(38.7, -9.1, "Portugal", "Lisbon",
                "Lisbon District", "Europe/Lisbon", "ISP", "0.0.0.0", provider);
    }

    private SimpleCacheManager buildCacheManager() {
        var manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                buildCache("geo-ip"),
                buildCache("geo-coordinates"),
                buildCache("geo-city")
        ));
        manager.afterPropertiesSet();
        return manager;
    }

    private CaffeineCache buildCache(String name) {
        return new CaffeineCache(name,
                Caffeine.newBuilder()
                        .expireAfterWrite(1, TimeUnit.HOURS)
                        .maximumSize(100)
                        .build());
    }
}
