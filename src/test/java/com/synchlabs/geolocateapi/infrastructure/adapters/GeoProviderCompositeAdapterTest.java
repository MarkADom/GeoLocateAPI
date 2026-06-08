package com.synchlabs.geolocateapi.infrastructure.adapters;

import com.synchlabs.geolocateapi.application.exception.ExternalServiceException;
import com.synchlabs.geolocateapi.domain.model.GeoLocationData;
import com.synchlabs.geolocateapi.infrastructure.client.ip.IpGeoClient;
import com.synchlabs.geolocateapi.infrastructure.client.ip.IpInfoFallbackClient;
import com.synchlabs.geolocateapi.infrastructure.client.reverse.BigDataCloudFallbackClient;
import com.synchlabs.geolocateapi.infrastructure.client.reverse.ReverseGeoClient;
import com.synchlabs.geolocateapi.infrastructure.client.search.CitySearchClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit test for the {@link GeoProviderCompositeAdapter}.
 *
 * Verifies that the composite adapter correctly delegates to the
 * appropriate provider clients, activates fallback chains on failure,
 * and maps provider responses into domain {@link GeoLocationData} objects.
 *
 * External calls are mocked to ensure isolation from network and provider logic.
 *
 * Type: Unit Test (Mocked Provider Clients).
 */
class GeoProviderCompositeAdapterTest {

    private IpGeoClient ipClient;
    private IpInfoFallbackClient ipInfoFallbackClient;
    private ReverseGeoClient reverseClient;
    private BigDataCloudFallbackClient bigDataCloudFallbackClient;
    private CitySearchClient cityClient;

    private GeoProviderCompositeAdapter adapter;

    @BeforeEach
    void setup() {
        ipClient = mock(IpGeoClient.class);
        ipInfoFallbackClient = mock(IpInfoFallbackClient.class);
        reverseClient = mock(ReverseGeoClient.class);
        bigDataCloudFallbackClient = mock(BigDataCloudFallbackClient.class);
        cityClient = mock(CitySearchClient.class);

        adapter = new GeoProviderCompositeAdapter(
                ipClient,
                ipInfoFallbackClient,
                reverseClient,
                bigDataCloudFallbackClient,
                cityClient
        );
    }

    // ========= IP LOOKUP =========

    @Test
    void shouldReturnResultFromIpProvider() {
        var mockData = new GeoLocationData(
                10.0, 20.0, "Portugal", "Lisbon",
                "Lisbon District", "Europe/Lisbon",
                "PT ISP", "1.1.1.1", "ip-api"
        );

        when(ipClient.findByIp("1.1.1.1")).thenReturn(mockData);

        var result = adapter.findByIp("1.1.1.1");

        assertEquals("Lisbon", result.city());
        verify(ipClient).findByIp("1.1.1.1");
        verifyNoInteractions(ipInfoFallbackClient);
    }

    @Test
    void shouldUseFallbackWhenIpProviderFails() {
        var fallbackData = new GeoLocationData(
                -33.8688, 151.2093, "AU", "Sydney",
                "New South Wales", null,
                "Cloudflare", "1.1.1.1", "ipinfo"
        );

        when(ipClient.findByIp("1.1.1.1")).thenThrow(new ExternalServiceException("upstream"));
        when(ipInfoFallbackClient.findByIp("1.1.1.1")).thenReturn(fallbackData);

        var result = adapter.findByIp("1.1.1.1");

        assertEquals("Sydney", result.city());
        verify(ipClient).findByIp("1.1.1.1");
        verify(ipInfoFallbackClient).findByIp("1.1.1.1");
    }

    @Test
    void shouldThrowWhenAllIpProvidersFail() {
        when(ipClient.findByIp("8.8.8.8")).thenThrow(new ExternalServiceException("upstream"));
        when(ipInfoFallbackClient.findByIp("8.8.8.8")).thenThrow(new ExternalServiceException("fallback failed"));

        var ex = assertThrows(ExternalServiceException.class,
                () -> adapter.findByIp("8.8.8.8"));

        assertTrue(ex.getMessage().contains("All providers failed"));
        verify(ipClient).findByIp("8.8.8.8");
        verify(ipInfoFallbackClient).findByIp("8.8.8.8");
    }

    // ========= CITY LOOKUP =========

    @Test
    void shouldReturnResultFromCityProvider() {
        var mockData = new GeoLocationData(
                38.7, -9.1, "Portugal", "Lisbon",
                "Lisbon District", "Europe/Lisbon",
                null, null, "open-meteo-search"
        );

        when(cityClient.findByCity("Lisbon")).thenReturn(mockData);

        var result = adapter.findByCity("Lisbon");

        assertEquals("Lisbon", result.city());
        verify(cityClient).findByCity("Lisbon");
    }

    @Test
    void shouldThrowIfCityProviderFails() {
        when(cityClient.findByCity("Nowhere"))
                .thenThrow(new ExternalServiceException("City not found"));

        assertThrows(ExternalServiceException.class,
                () -> adapter.findByCity("Nowhere"));

        verify(cityClient).findByCity("Nowhere");
    }

    // ========= COORDINATES LOOKUP =========

    @Test
    void shouldReturnResultFromReverseProvider() {
        var mockData = new GeoLocationData(
                40.0, -8.0, "Portugal", "Coimbra",
                "Coimbra District", "Europe/Lisbon",
                null, null, "nominatim-reverse"
        );

        when(reverseClient.findByCoordinates(40.0, -8.0)).thenReturn(mockData);

        var result = adapter.findByCoordinates(40.0, -8.0);

        assertEquals("Coimbra", result.city());
        verify(reverseClient).findByCoordinates(40.0, -8.0);
        verifyNoInteractions(bigDataCloudFallbackClient);
    }

    @Test
    void shouldUseFallbackWhenReverseProviderFails() {
        var fallbackData = new GeoLocationData(
                -33.8688, 151.2093, "Australia", "Sydney",
                "New South Wales", null,
                null, null, "bigdatacloud-reverse"
        );

        when(reverseClient.findByCoordinates(-33.8688, 151.2093))
                .thenThrow(new ExternalServiceException("Nominatim down"));
        when(bigDataCloudFallbackClient.findByCoordinates(-33.8688, 151.2093))
                .thenReturn(fallbackData);

        var result = adapter.findByCoordinates(-33.8688, 151.2093);

        assertEquals("Sydney", result.city());
        verify(reverseClient).findByCoordinates(-33.8688, 151.2093);
        verify(bigDataCloudFallbackClient).findByCoordinates(-33.8688, 151.2093);
    }

    @Test
    void shouldThrowWhenAllReverseProvidersFail() {
        when(reverseClient.findByCoordinates(10.0, 10.0))
                .thenThrow(new ExternalServiceException("No address"));
        when(bigDataCloudFallbackClient.findByCoordinates(10.0, 10.0))
                .thenThrow(new ExternalServiceException("fallback failed"));

        var ex = assertThrows(ExternalServiceException.class,
                () -> adapter.findByCoordinates(10.0, 10.0));

        assertTrue(ex.getMessage().contains("All providers failed"));
        verify(reverseClient).findByCoordinates(10.0, 10.0);
        verify(bigDataCloudFallbackClient).findByCoordinates(10.0, 10.0);
    }
}
