package com.synchlabs.geolocateapi.presentation.ratelimit;

import java.time.Duration;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import lombok.Getter;

@Getter
public enum RateLimitTier {

    IP_LOOKUP(30, Duration.ofMinutes(1)),
    GEO_SEARCH(60, Duration.ofMinutes(1)),
    DEFAULT(60, Duration.ofMinutes(1));

    private final long capacity;
    private final Duration refillDuration;

    RateLimitTier(long capacity, Duration refillDuration) {
        this.capacity = capacity;
        this.refillDuration = refillDuration;
    }

    public BucketConfiguration toConfiguration() {
        return BucketConfiguration.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(capacity, refillDuration)
                        .build()
                )
                .build();
    }
}
