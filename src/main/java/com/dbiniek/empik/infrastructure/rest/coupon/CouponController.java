package com.dbiniek.empik.infrastructure.rest.coupon;

import com.dbiniek.empik.application.coupon.CouponService;
import com.dbiniek.empik.application.coupon.dto.CouponDto;
import com.dbiniek.empik.application.coupon.dto.CreateResult;
import com.dbiniek.empik.application.coupon.dto.RedeemDto;
import com.dbiniek.empik.application.coupon.dto.RedeemResult;
import com.dbiniek.empik.infrastructure.rest.coupon.dto.CreateCouponDto;
import com.dbiniek.empik.infrastructure.rest.coupon.dto.RedeemCouponDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("v1/coupon")
@RequiredArgsConstructor
@Tag(name = "Coupon", description = "Coupon management")
public class CouponController {

    private final CouponService couponService;

    @Operation(summary = "Create a new coupon")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Coupon created"),
            @ApiResponse(responseCode = "400", description = "Wrong input"),
            @ApiResponse(responseCode = "409", description = "Coupon with this code already exists")
    })
    @PostMapping
    public ResponseEntity<CouponDto> createCoupon(@Valid @RequestBody CreateCouponDto request) {
        var result = couponService.createCoupon(request.code(), request.maxUse(), request.countryCode());
        return switch (result) {
            case CreateResult.Created created -> ResponseEntity.created(URI.create("v1/coupon/redeem")).body(created.coupon());
            case CreateResult.AlreadyExist alreadyExist -> ResponseEntity.status(HttpStatus.CONFLICT).body(alreadyExist.coupon());
        };
    }

    @Operation(summary = "Redeem a coupon")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Coupon redeemed successfully"),
            @ApiResponse(responseCode = "404", description = "Coupon not found"),
            @ApiResponse(responseCode = "403", description = "Country not allowed"),
            @ApiResponse(responseCode = "410", description = "Coupon exhausted"),
            @ApiResponse(responseCode = "503", description = "Country decoding unavailable")
    })
    @PutMapping("/redeem")
    public ResponseEntity<RedeemDto> redeemCoupon(@Valid @RequestBody RedeemCouponDto request, HttpServletRequest httpRequest) {
        var result = couponService.redeemCoupon(request.code(), extractIp(httpRequest));
        return switch (result) {
            case RedeemResult.Redeemed redeemed -> ResponseEntity.ok().body(new RedeemDto(redeemed.couponCode()));
            case RedeemResult.CouponDoesntExist couponDoesntExist -> ResponseEntity.notFound().build();
            case RedeemResult.CouponExhausted couponExhausted -> ResponseEntity.status(HttpStatus.GONE).body(new RedeemDto(couponExhausted.couponCode()));
            case RedeemResult.CountryNotAccepted countryNotAccepted -> ResponseEntity.status(HttpStatus.FORBIDDEN).body(new RedeemDto(countryNotAccepted.couponCode()));
        };
    }

    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
