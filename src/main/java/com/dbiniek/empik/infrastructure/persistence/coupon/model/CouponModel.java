package com.dbiniek.empik.infrastructure.persistence.coupon.model;

import com.dbiniek.empik.domain.coupon.Coupon;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Entity
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "coupons")
public class CouponModel {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String uuid;
    private String code;
    private LocalDate created;
    private int maxUse;
    private int currentUse;
    private String countryCode;

    public static CouponModel from(Coupon coupon) {
        return new CouponModel(
                coupon.id(),
                coupon.code(),
                coupon.created(),
                coupon.maxUse(),
                coupon.currentUse(),
                coupon.countryCode());
    }

    public Coupon toCoupon() {
        return new Coupon(uuid, code, created, maxUse, currentUse, countryCode);
    }
}
