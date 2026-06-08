package com.synchlabs.geolocateapi.application.cache;

/**
 * Thread-local flag signalling whether the last geolocation lookup was served from cache.
 *
 * Set by GeoService on every cache access (hit or miss) and read by
 * GeoLocationResponse.from() to populate the 'cached' response field.
 *
 * Each request thread gets its own isolated flag — no cross-request state leaks.
 */
public final class CacheHitContext {

    private static final ThreadLocal<Boolean> HIT = ThreadLocal.withInitial(() -> false);

    public static void markHit()  { HIT.set(true);  }
    public static void markMiss() { HIT.set(false); }
    public static boolean isHit() { return HIT.get(); }

    private CacheHitContext() {}
}
