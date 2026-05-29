package com.dbiniek.empik.application.coupon.dto;

public sealed interface CreateResult {

    record Created(CouponDto coupon) implements CreateResult {
    }

    record AlreadyExist(CouponDto coupon) implements CreateResult {
    }
}
