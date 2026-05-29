package com.dbiniek.empik.application.coupon.dto;

import com.dbiniek.empik.domain.coupon.Coupon;

import java.time.LocalDate;

public record CouponDto(String code, LocalDate created, int maxUse, int currentUse, String countryCode) {

    public static CouponDto from(Coupon coupon) {
        return new CouponDto(
                coupon.code(),
                coupon.created(),
                coupon.maxUse(),
                coupon.currentUse(),
                coupon.countryCode());
    }
}
