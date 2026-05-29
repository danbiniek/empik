package com.dbiniek.empik.domain;

import com.dbiniek.empik.domain.coupon.Coupon;
import com.dbiniek.empik.domain.coupon.CouponCodeCannotBeEmptyException;
import com.dbiniek.empik.domain.coupon.CouponMaxUseCannotLessThenOneException;
import com.dbiniek.empik.domain.coupon.RedeemStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Coupon - unit tests")
class CouponTest {

    @Nested
    @DisplayName("Redeem coupon tests")
    class RedeemCoupon {
        @Test
        @DisplayName("Can redeem coupon when max use is greater then current use(eg. maxUse=10, currentUse=9) and country is correct")
        void should_RedeemCoupon() {
            var coupon = new Coupon("id", "Code", LocalDate.now(), 10, 9, "PL");

            var redeemed = coupon.redeem("PL");

            var expected = new Coupon("id", "Code", LocalDate.now(), 10, 10, "PL");
            assertThat(redeemed).isEqualTo(new RedeemStatus.Success(expected));
        }

        @Test
        @DisplayName("Can't redeem coupon when max use is less then current use(eg. maxUse=10, currentUse=19) and country is correct")
        void shouldNot_RedeemCoupon_WhenCurrentUse_IsGreaterThenMaxUse() {
            var coupon = new Coupon("id", "Code", LocalDate.now(), 10, 19, "PL");

            var redeemed = coupon.redeem("PL");

            assertThat(redeemed).isEqualTo(new RedeemStatus.CouponExhausted());
        }

        @Test
        @DisplayName("Can't redeem coupon when max use is equal to current use(eg. maxUse=10, currentUse=10) and country is correct")
        void shouldNot_RedeemCoupon_WhenCurrentUse_IsEqualToMaxUse() {
            var coupon = new Coupon("id", "Code", LocalDate.now(), 10, 10, "PL");

            var redeemed = coupon.redeem("PL");

            assertThat(redeemed).isEqualTo(new RedeemStatus.CouponExhausted());
        }

        @Test
        @DisplayName("Can't redeem coupon when max use is greater then current use(eg. maxUse=10, currentUse=9) and country code is not matching")
        void shouldNot_RedeemCoupon_WhenMaxUse_IsEqualToCurrentUse_AndCountry_IsNotMatching() {
            var coupon = new Coupon("id", "Code", LocalDate.now(), 10, 0, "PL");

            var redeemed = coupon.redeem("US");

            assertThat(redeemed).isEqualTo(new RedeemStatus.CountryNotAllowed());
        }
    }

    @Nested
    @DisplayName("Create coupon tests")
    class CreateCoupon {
        @Test
        @DisplayName("Should create coupon with correct defaults")
        void shouldCreate_Coupon_WithCorrectDefaults() {
            var coupon = Coupon.of("code", 100, "PL");

            assertThat(coupon.id()).isNull();
            assertThat(coupon.code()).isEqualTo("CODE");
            assertThat(coupon.created()).isEqualTo(LocalDate.now());
            assertThat(coupon.maxUse()).isEqualTo(100);
            assertThat(coupon.currentUse()).isEqualTo(0);
            assertThat(coupon.countryCode()).isEqualTo("PL");
        }

        @Test
        @DisplayName("Should not create coupon without code")
        void shouldNot_CreateCoupon_WithoutCode() {
            assertThatThrownBy(() -> Coupon.of("", 100, "PL")).isInstanceOf(CouponCodeCannotBeEmptyException.class);
            assertThatThrownBy(() -> Coupon.of(null, 100, "PL")).isInstanceOf(CouponCodeCannotBeEmptyException.class);
        }

        @Test
        @DisplayName("Should not create coupon with max use less then one")
        void shouldNot_CreateCoupon_WithMaxUse_LessThenOne() {
            assertThatThrownBy(() -> Coupon.of("code", 0, "PL")).isInstanceOf(CouponMaxUseCannotLessThenOneException.class);
            assertThatThrownBy(() -> Coupon.of("code", -100, "PL")).isInstanceOf(CouponMaxUseCannotLessThenOneException.class);
        }
    }
}