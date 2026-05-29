package com.dbiniek.empik.infrastructure.rest;

import com.dbiniek.empik.domain.coupon.CouponCodeCannotBeEmptyException;
import com.dbiniek.empik.domain.coupon.CouponMaxUseCannotLessThenOneException;
import com.dbiniek.empik.infrastructure.clients.GeoLocationUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(GeoLocationUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErrorResponse<String> handleGeoLocationUnavailable(GeoLocationUnavailableException ex) {
        return new ErrorResponse<>("COUNTRY_DECODE_UNAVAILABE", ex.getMessage());
    }

    @ExceptionHandler(CouponMaxUseCannotLessThenOneException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse<String> handleBadMaxUse(CouponMaxUseCannotLessThenOneException ex) {
        return new ErrorResponse<>("COUPON_MAX_USE_INCORRECT", ex.getMessage());
    }

    @ExceptionHandler(CouponCodeCannotBeEmptyException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse<String> handleGeoLocationUnavailable(CouponCodeCannotBeEmptyException ex) {
        return new ErrorResponse<>("COUPON_CODE_INCORRECT", ex.getMessage());
    }

    public record ErrorResponse<T>(String code, T object) {
    }
}
