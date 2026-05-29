package com.dbiniek.empik.application.coupon;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class CouponMetrics {

    private final Counter createSuccess;
    private final Counter createAlreadyExist;
    private final Counter redeemSuccess;
    private final Counter redeemFailedCountry;
    private final Counter redeemFailedExhausted;
    private final Counter redeemFailedNotExist;

    public CouponMetrics(MeterRegistry meterRegistry) {
        this.createSuccess = meterRegistry.counter("coupon.create.success");
        this.createAlreadyExist = meterRegistry.counter("coupon.create.already_exist");
        this.redeemSuccess = meterRegistry.counter("coupon.redeem.success");
        this.redeemFailedCountry = Counter.builder("coupon.redeem.failed")
                .tag("reason", "country_not_allowed")
                .register(meterRegistry);
        this.redeemFailedExhausted = Counter.builder("coupon.redeem.failed")
                .tag("reason", "exhausted")
                .register(meterRegistry);
        this.redeemFailedNotExist = Counter.builder("coupon.redeem.failed")
                .tag("reason", "not_exist")
                .register(meterRegistry);
    }

    public void created() {
        createSuccess.increment();
    }

    public void createAlreadyExist() {
        createAlreadyExist.increment();
    }

    public void redeemed() {
        redeemSuccess.increment();
    }

    public void redeemFailedCountry() {
        redeemFailedCountry.increment();
    }

    public void redeemFailedExhausted() {
        redeemFailedExhausted.increment();
    }

    public void redeemFailedNotExist() {
        redeemFailedNotExist.increment();
    }
}
