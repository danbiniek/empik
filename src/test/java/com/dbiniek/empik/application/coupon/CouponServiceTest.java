package com.dbiniek.empik.application.coupon;

import com.dbiniek.empik.application.coupon.dto.CreateResult;
import com.dbiniek.empik.application.coupon.dto.RedeemResult;
import com.dbiniek.empik.domain.coupon.Coupon;
import com.dbiniek.empik.domain.coupon.CouponRepository;
import com.dbiniek.empik.domain.coupon.GeoLocationClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.never;


@ExtendWith(MockitoExtension.class)
class CouponServiceTest {

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private GeoLocationClient geoLocationClient;

    @Mock
    private CouponMetrics couponMetrics;

    @InjectMocks
    private CouponService couponService;

    @Test
    @DisplayName("Should create new coupon when code is not used")
    void createCoupon_shouldReturnCreated_whenCouponDoesNotExist() {
        var result = couponService.createCoupon("LATO", 10, "PL");

        assertThat(result).isInstanceOf(CreateResult.Created.class);
        then(couponRepository).should().save(any(Coupon.class));
    }

    @Test
    @DisplayName("Should create new coupon when code is not used")
    void createCoupon_shouldReturnCreated_whenCouponDoesNotExist_andCountryCodeIsEmpty() {
        var result = couponService.createCoupon("LATO", 10, null);

        assertThat(result).isInstanceOf(CreateResult.Created.class);
        then(couponRepository).should().save(any(Coupon.class));
    }

    @Test
    @DisplayName("Should return existing coupon when code already exist")
    void createCoupon_shouldReturnAlreadyExist_whenCouponExists() {
        var existing = Coupon.of("LATO", 100, "PL");
        given(couponRepository.findByCode("LATO")).willReturn(Optional.of(existing));

        var result = couponService.createCoupon("LATO", 10, "PL");

        assertThat(result).isInstanceOf(CreateResult.AlreadyExist.class);
    }

    @Test
    @DisplayName("Should return existing coupon when code created in between find and save")
    void createCoupon_shouldReturnAlreadyExist_whenCouponCreatedInTheMeantime() {
        var existing = Coupon.of("LATO", 100, "PL");
        given(couponRepository.findByCode("LATO")).willReturn(Optional.empty()).willReturn(Optional.of(existing));
        willThrow(new DataIntegrityViolationException("duplicate"))
                .given(couponRepository)
                .save(any());

        var result = couponService.createCoupon("LATO", 10, "PL");

        assertThat(result).isInstanceOf(CreateResult.AlreadyExist.class);
    }

    @Test
    @DisplayName("Should not redeem coupon when code doesnt exist")
    void redeemCoupon_shouldReturnCouponDoesntExist_whenCouponNotFound() {
        given(couponRepository.findByCodeForUpdate("LATO")).willReturn(Optional.empty());

        var result = couponService.redeemCoupon("LATO", "1.2.3.4");

        assertThat(result).isInstanceOf(RedeemResult.CouponDoesntExist.class);
        then(geoLocationClient).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("Should redeem coupon when code exist and country code is matching")
    void redeemCoupon_shouldReturnRedeemed_whenSuccess() {
        var coupon = Coupon.of("LATO", 10, "PL");
        given(couponRepository.findByCodeForUpdate("LATO")).willReturn(Optional.of(coupon));
        given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("PL");

        var result = couponService.redeemCoupon("LATO", "1.2.3.4");

        assertThat(result).isInstanceOf(RedeemResult.Redeemed.class);
        then(couponRepository).should().save(any(Coupon.class));
    }

    @Test
    @DisplayName("Should redeem coupon when code exist and configured country code is empty")
    void redeemCoupon_whenCountryCodeNotConfigured_shouldReturnRedeemed_whenSuccess() {
        var coupon = Coupon.of("LATO", 10, null);
        given(couponRepository.findByCodeForUpdate("LATO")).willReturn(Optional.of(coupon));

        var result = couponService.redeemCoupon("LATO", "1.2.3.4");

        assertThat(result).isInstanceOf(RedeemResult.Redeemed.class);
        then(couponRepository).should().save(any(Coupon.class));
    }

    @Test
    @DisplayName("Should not redeem coupon when code exist but country code is not matching")
    void redeemCoupon_shouldReturnCountryNotAccepted_whenCountryNotAllowed() {
        var coupon = Coupon.of("LATO", 10, "PL");
        given(couponRepository.findByCodeForUpdate("LATO")).willReturn(Optional.of(coupon));
        given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("DE");

        var result = couponService.redeemCoupon("LATO", "1.2.3.4");

        assertThat(result).isInstanceOf(RedeemResult.CountryNotAccepted.class);
        then(couponRepository).should(never()).save(any());
    }

    @Test
    @DisplayName("Should not redeem coupon when code exist, country code is matching but coupon is exhausted(currentUse >= maxUse)")
    void redeemCoupon_shouldReturnCouponExpired_whenExpired() {
        var coupon = new Coupon("id", "LATO", LocalDate.now(), 10, 10, "PL");
        given(couponRepository.findByCodeForUpdate("LATO")).willReturn(Optional.of(coupon));
        given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("PL");

        var result = couponService.redeemCoupon("LATO", "1.2.3.4");

        assertThat(result).isInstanceOf(RedeemResult.CouponExhausted.class);
        then(couponRepository).should(never()).save(any());
    }
}