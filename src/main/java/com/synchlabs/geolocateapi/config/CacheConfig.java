package com.synchlabs.geolocateapi.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    @Value("${cache.geo-ip.ttl}")
    private long geoIpTtl;

    @Value("${cache.geo-coordinates.ttl}")
    private long geoCoordinatesTtl;

    @Value("${cache.geo-city.ttl}")
    private long geoCityTtl;

    @Value("${cache.max-size}")
    private long maxSize;

    @Bean
    public CacheManager cacheManager() {
        var manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                buildCache("geo-ip",          geoIpTtl),
                buildCache("geo-coordinates", geoCoordinatesTtl),
                buildCache("geo-city",        geoCityTtl)
        ));
        return manager;
    }

    private CaffeineCache buildCache(String name, long ttlSeconds) {
        var cache = Caffeine.newBuilder()
                .expireAfterWrite(ttlSeconds, TimeUnit.SECONDS)
                .maximumSize(maxSize)
                .build();
        return new CaffeineCache(name, cache);
    }
}
