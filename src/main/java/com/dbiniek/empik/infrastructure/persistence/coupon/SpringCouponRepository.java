package com.dbiniek.empik.infrastructure.persistence.coupon;

import com.dbiniek.empik.infrastructure.persistence.coupon.model.CouponModel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SpringCouponRepository extends JpaRepository<CouponModel, String> {

    Optional<CouponModel> findByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CouponModel c WHERE upper(c.code) = upper(:code)")
    Optional<CouponModel> findByCodeForUpdate(@Param("code") String code);
}
