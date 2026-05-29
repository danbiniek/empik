package com.dbiniek.empik.application.coupon.dto;

public sealed interface RedeemResult {
    record Redeemed(String couponCode) implements RedeemResult {
    }

    record CouponDoesntExist() implements RedeemResult {
    }

    record CouponExhausted(String couponCode) implements RedeemResult {
    }

    record CountryNotAccepted(String couponCode) implements RedeemResult {
    }
}
