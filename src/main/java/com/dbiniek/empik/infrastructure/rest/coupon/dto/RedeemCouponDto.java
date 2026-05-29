package com.dbiniek.empik.infrastructure.rest.coupon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record RedeemCouponDto(
        @NotBlank
        @Schema(description = "Unique coupon code", example = "WIOSNA")
        String code) {
}
