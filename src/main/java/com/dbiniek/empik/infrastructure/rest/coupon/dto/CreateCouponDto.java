package com.dbiniek.empik.infrastructure.rest.coupon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request to create a new coupon")
public record CreateCouponDto(
        @NotBlank
        @Schema(description = "Unique coupon code", example = "WIOSNA")
        String code,
        @Min(1)
        @Schema(description = "Maximum number of uses", example = "100")
        int maxUse,
        @Pattern(regexp = "^[A-Z]{2}$")
        @Schema(description = "ISO 3166-1 alpha-2 country code, null means no restriction", example = "PL")
        String countryCode) {
}
