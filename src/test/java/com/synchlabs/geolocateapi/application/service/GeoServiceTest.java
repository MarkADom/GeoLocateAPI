package com.synchlabs.geolocateapi.application.service;

import com.synchlabs.geolocateapi.application.exception.ExternalServiceException;
import com.synchlabs.geolocateapi.application.port.in.GeoQueryUseCase;
import com.synchlabs.geolocateapi.application.port.out.GeoProviderPort;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit test for the {@link GeoService}.
 *
 * Ensures correct orchestration of application-level logic and that the service:
 * - delegates to the {@link GeoProviderPort} on cache miss
 * - maps provider data into domain models
 * - propagates expected exceptions
 *
 * The CacheManager is mocked to always return a cache miss, isolating delegation logic.
 *
 * Type: Pure Unit Test (Mocked Port + Mocked Cache).
 */
class GeoServiceTest {

    private GeoProviderPort provider;
    private GeoQueryUseCase service;

    @BeforeEach
    void setup() {
        provider = mock(GeoProviderPort.class);

        var mockCache = mock(Cache.class);
        when(mockCache.get(any(), eq(GeoLocationData.class))).thenReturn(null);

        var mockCacheManager = mock(CacheManager.class);
        when(mockCacheManager.getCache(any())).thenReturn(mockCache);

        service = new GeoService(provider, mockCacheManager);
    }

    @Test
    void shouldDelegateFindByIpToProvider() {
        var data = dummy();
        when(provider.findByIp("8.8.8.8")).thenReturn(data);

        var result = service.findByIp("8.8.8.8");

        assertEquals(data, result);
        verify(provider, times(1)).findByIp("8.8.8.8");
    }

    @Test
    void shouldDelegateFindByCoordinatesToProvider() {
        var data = dummy();
        when(provider.findByCoordinates(10.0, 20.0)).thenReturn(data);

        var result = service.findByCoordinates(10.0, 20.0);

        assertEquals(data, result);
        verify(provider).findByCoordinates(10.0, 20.0);
    }

    @Test
    void shouldDelegateFindByCityToProvider() {
        var data = dummy();
        when(provider.findByCity("Lisbon")).thenReturn(data);

        var result = service.findByCity("Lisbon");

        assertEquals(data, result);
        verify(provider).findByCity("Lisbon");
    }

    @Test
    void shouldPropagateProviderExceptions() {
        when(provider.findByIp("1.1.1.1"))
                .thenThrow(new ExternalServiceException("provider failure"));

        assertThrows(ExternalServiceException.class,
                () -> service.findByIp("1.1.1.1"));
    }

    private GeoLocationData dummy() {
        return new GeoLocationData(0, 0, "PT", "Lisbon", "Lisbon District",
                "Europe/Lisbon", "ISP", "0.0.0.0", "test");
    }
}
