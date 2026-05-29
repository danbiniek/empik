package com.dbiniek.empik.infrastructure.clients;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class GeoLocationMetrics {

    private final Counter primarySuccess;
    private final Counter primaryFailed;
    private final Counter fallbackSuccess;
    private final Counter fallbackFailed;

    public GeoLocationMetrics(MeterRegistry meterRegistry) {
        this.primarySuccess = Counter.builder("geolocation.success")
                .tag("flow", "primary")
                .register(meterRegistry);
        this.primaryFailed = Counter.builder("geolocation.failed")
                .tag("flow", "primary")
                .register(meterRegistry);
        this.fallbackSuccess = Counter.builder("geolocation.success")
                .tag("flow", "fallback")
                .register(meterRegistry);
        this.fallbackFailed = Counter.builder("geolocation.failed")
                .tag("flow", "fallback")
                .register(meterRegistry);
    }

    void primarySuccess() {
        primarySuccess.increment();
    }

    void primaryFailed() {
        primaryFailed.increment();
    }

    void fallbackSuccess() {
        fallbackSuccess.increment();
    }

    void fallbackFailed() {
        fallbackFailed.increment();
    }
}
