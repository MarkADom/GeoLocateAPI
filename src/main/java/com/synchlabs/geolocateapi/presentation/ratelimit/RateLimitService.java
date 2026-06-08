package com.synchlabs.geolocateapi.presentation.ratelimit;


import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public Bucket resolveBucket(String clientId, RateLimitTier tier) {
        var key = clientId + ":" + tier.name();
        return buckets.computeIfAbsent(key, k->
                Bucket.builder()
                        .addLimit(tier.toConfiguration().getBandwidths()[0])
                        .build()
        );
    }

    public String resolveClientId(HttpServletRequest request) {
        var forwarded = request.getHeader("X-Forwarded-For");
        if(forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
