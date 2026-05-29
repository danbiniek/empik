package com.dbiniek.empik.domain.coupon;

import java.util.Optional;

public interface CouponRepository {

    void save(Coupon coupon);

    Optional<Coupon> findByCodeForUpdate(String code);

    Optional<Coupon> findByCode(String code);

}
