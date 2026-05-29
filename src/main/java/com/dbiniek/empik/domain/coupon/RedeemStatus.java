package com.dbiniek.empik.domain.coupon;

public sealed interface RedeemStatus {
    record Success(Coupon updatedCoupon) implements RedeemStatus {
    }

    record CountryNotAllowed() implements RedeemStatus {
    }

    record CouponExhausted() implements RedeemStatus {
    }
}
