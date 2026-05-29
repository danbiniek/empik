package com.dbiniek.empik.infrastructure.persistence.coupon;

import com.dbiniek.empik.domain.coupon.Coupon;
import com.dbiniek.empik.domain.coupon.CouponRepository;
import com.dbiniek.empik.infrastructure.persistence.coupon.model.CouponModel;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@AllArgsConstructor
public class JpaCouponRepository implements CouponRepository {

    private final SpringCouponRepository springCouponRepository;

    @Override
    public void save(Coupon coupon) {
        springCouponRepository.saveAndFlush(CouponModel.from(coupon));
    }

    @Override
    public Optional<Coupon> findByCodeForUpdate(String code) {
        var maybeCoupon = springCouponRepository.findByCodeForUpdate(code);
        return maybeCoupon.map(CouponModel::toCoupon);
    }

    @Override
    public Optional<Coupon> findByCode(String code) {
        var maybeCoupon = springCouponRepository.findByCodeIgnoreCase(code);
        return maybeCoupon.map(CouponModel::toCoupon);
    }

    public void deleteAll() {
        springCouponRepository.deleteAll();
    }
}
