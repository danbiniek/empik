package com.dbiniek.empik.domain.coupon;

import java.time.LocalDate;

public record Coupon(String id, String code, LocalDate created, int maxUse, int currentUse, String countryCode) {

    public static Coupon of(String code, int maxUse, String countryCode) {
        if (code == null || code.isBlank()) {
            throw new CouponCodeCannotBeEmptyException();
        }
        if (maxUse < 1) {
            throw new CouponMaxUseCannotLessThenOneException();
        }
        return new Coupon(null, code.toUpperCase(), LocalDate.now(), maxUse, 0, countryCode == null || countryCode.isBlank() ? null : countryCode);
    }

    public RedeemStatus redeem(String countryCode) {
        if (this.countryCode != null && !this.countryCode.equalsIgnoreCase(countryCode)) {
            return new RedeemStatus.CountryNotAllowed();
        }
        if (currentUse >= maxUse) {
            return new RedeemStatus.CouponExhausted();
        }
        return new RedeemStatus.Success(new Coupon(
                this.id,
                this.code,
                this.created,
                this.maxUse,
                this.currentUse + 1,
                this.countryCode));
    }
}
