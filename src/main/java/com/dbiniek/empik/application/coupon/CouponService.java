package com.dbiniek.empik.application.coupon;

import com.dbiniek.empik.application.coupon.dto.CouponDto;
import com.dbiniek.empik.application.coupon.dto.CreateResult;
import com.dbiniek.empik.application.coupon.dto.RedeemResult;
import com.dbiniek.empik.domain.coupon.Coupon;
import com.dbiniek.empik.domain.coupon.CouponRepository;
import com.dbiniek.empik.domain.coupon.GeoLocationClient;
import com.dbiniek.empik.domain.coupon.RedeemStatus;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponRepository couponRepository;
    private final GeoLocationClient geoLocationClient;
    private final CouponMetrics couponMetrics;

    @Timed(value = "coupon.create.time", description = "Time of coupon creation", percentiles = {0.5, 0.95, 0.99})
    public CreateResult createCoupon(String code, int maxUse, String countryCode) {
        try {
            var existing = couponRepository.findByCode(code);
            if (existing.isPresent()) {
                log.info("Coupon {} already exist", code);
                couponMetrics.createAlreadyExist();
                return new CreateResult.AlreadyExist(CouponDto.from(existing.get()));
            }
            var newCoupon = Coupon.of(code, maxUse, countryCode);
            couponRepository.save(newCoupon);
            log.info("Coupon {} created", code);
            couponMetrics.created();
            return new CreateResult.Created(CouponDto.from(newCoupon));
        } catch (DataIntegrityViolationException e) {
            var existing = couponRepository.findByCode(code).orElseThrow();
            log.info("Coupon {} already exist", code);
            couponMetrics.createAlreadyExist();
            return new CreateResult.AlreadyExist(CouponDto.from(existing));
        }
    }

    @Transactional
    @Timed(value = "coupon.redeem.time", description = "Time of coupon redemption", percentiles = {0.5, 0.95, 0.99})
    public RedeemResult redeemCoupon(String code, String ip) {
        log.info("Coupon {}, {} redeem attempt", code, ip);
        var maybeCoupon = couponRepository.findByCodeForUpdate(code);
        if (maybeCoupon.isEmpty()) {
            log.info("Coupon {} doesnt exist", code);
            couponMetrics.redeemFailedNotExist();
            return new RedeemResult.CouponDoesntExist();
        }
        var coupon = maybeCoupon.get();
        var countryCode = coupon.countryCode() == null ? null : geoLocationClient.getCountryCode(ip);
        var redeemStatus = coupon.redeem(countryCode);
        return switch (redeemStatus) {
            case RedeemStatus.Success success -> {
                couponRepository.save(success.updatedCoupon());
                log.info("Coupon {} redeemed(maxUse={}, currentUse={})", code, coupon.maxUse(), coupon.currentUse());
                couponMetrics.redeemed();
                yield new RedeemResult.Redeemed(code);
            }
            case RedeemStatus.CountryNotAllowed cna -> {
                log.info("Coupon {} redeemed failed. Country not supported {}", code, countryCode);
                couponMetrics.redeemFailedCountry();
                yield new RedeemResult.CountryNotAccepted(code);
            }
            case RedeemStatus.CouponExhausted ce -> {
                log.info("Coupon {} redeemed failed. Coupon expired", code);
                couponMetrics.redeemFailedExhausted();
                yield new RedeemResult.CouponExhausted(code);
            }
        };
    }
}
