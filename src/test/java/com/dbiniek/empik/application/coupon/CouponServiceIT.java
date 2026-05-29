package com.dbiniek.empik.application.coupon;

import com.dbiniek.empik.application.coupon.dto.CouponDto;
import com.dbiniek.empik.application.coupon.dto.CreateResult;
import com.dbiniek.empik.application.coupon.dto.RedeemResult;
import com.dbiniek.empik.domain.coupon.CouponCodeCannotBeEmptyException;
import com.dbiniek.empik.domain.coupon.CouponMaxUseCannotLessThenOneException;
import com.dbiniek.empik.domain.coupon.GeoLocationClient;
import com.dbiniek.empik.infrastructure.persistence.coupon.JpaCouponRepository;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@SpringBootTest
@Testcontainers
class CouponServiceIT {
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private CouponService couponService;

    @Autowired
    private JpaCouponRepository couponRepository;

    @MockitoBean
    private GeoLocationClient geoLocationClient;

    @BeforeEach
    void cleanup() {
        couponRepository.deleteAll();
    }

    @Nested
    @DisplayName("Create coupon integration tests")
    class CreateCoupon {

        @Test
        void createCoupon_shouldReturnCreated_whenCouponDoesNotExist() {
            var result = couponService.createCoupon("LATO", 10, "PL");

            assertThat(result)
                    .asInstanceOf(InstanceOfAssertFactories.type(CreateResult.Created.class))
                    .extracting(CreateResult.Created::coupon)
                    .isEqualTo(new CouponDto("LATO", LocalDate.now(), 10, 0, "PL"));
        }

        @Test
        void createCoupon_shouldReturnCreated_whenCouponDoesNotExist_andCountryCodeEmpty() {
            var result = couponService.createCoupon("LATO", 10, "");

            assertThat(result)
                    .asInstanceOf(InstanceOfAssertFactories.type(CreateResult.Created.class))
                    .extracting(CreateResult.Created::coupon)
                    .isEqualTo(new CouponDto("LATO", LocalDate.now(), 10, 0, null));
        }

        @Test
        void createCoupon_shouldReturnCreated_whenCouponDoesNotExist_andCountryCodeNull() {
            var result = couponService.createCoupon("LATO", 10, null);

            assertThat(result).asInstanceOf(InstanceOfAssertFactories.type(CreateResult.Created.class))
                    .extracting(CreateResult.Created::coupon)
                    .isEqualTo(new CouponDto("LATO", LocalDate.now(), 10, 0, null));
        }

        @Test
        void createCoupon_shouldPersistCoupon_whenCreated() {
            couponService.createCoupon("LATO", 10, "PL");

            assertThat(couponRepository.findByCode("LATO")).isPresent();
        }

        @Test
        void createCoupon_shouldThrowException_whenCouponCreatedWithWrongCode() {
            assertThatThrownBy(() -> couponService.createCoupon("", 10, "PL")).isInstanceOf(CouponCodeCannotBeEmptyException.class);
            assertThatThrownBy(() -> couponService.createCoupon(null, 10, "PL")).isInstanceOf(CouponCodeCannotBeEmptyException.class);
        }

        @Test
        void createCoupon_shouldThrowException_whenCouponCreatedWithWrongMaxUse() {
            assertThatThrownBy(() -> couponService.createCoupon("LATO", 0, "PL")).isInstanceOf(CouponMaxUseCannotLessThenOneException.class);
            assertThatThrownBy(() -> couponService.createCoupon("LATO", -10, "PL")).isInstanceOf(CouponMaxUseCannotLessThenOneException.class);
        }
    }

    @Nested
    @DisplayName("Redeem coupon integration tests")
    class RedeemCouponIT {

        @Test
        void redeemCoupon_shouldReturnDoesntExist_whenCouponNotFound() {
            var result = couponService.redeemCoupon("NOT_EXISTING", "1.2.3.4");

            assertThat(result).isInstanceOf(RedeemResult.CouponDoesntExist.class);
            then(geoLocationClient).shouldHaveNoInteractions();
        }

        @Test
        void redeemCoupon_shouldReturnRedeemed_whenSuccess() {
            couponService.createCoupon("LATO", 10, "PL");
            given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("PL");

            var result = couponService.redeemCoupon("LATO", "1.2.3.4");

            assertThat(result).asInstanceOf(InstanceOfAssertFactories.type(RedeemResult.Redeemed.class))
                    .extracting(RedeemResult.Redeemed::couponCode)
                    .isEqualTo("LATO");
        }

        @Test
        void redeemCoupon_shouldReturnRedeemed_whenNoCountryCode() {
            couponService.createCoupon("LATO", 10, null);
            given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("PL");

            var result = couponService.redeemCoupon("LATO", "1.2.3.4");

            assertThat(result).asInstanceOf(InstanceOfAssertFactories.type(RedeemResult.Redeemed.class))
                    .extracting(RedeemResult.Redeemed::couponCode)
                    .isEqualTo("LATO");
        }

        @Test
        void redeemCoupon_shouldReturnCountryNotAccepted_whenWrongCountry() {
            couponService.createCoupon("LATO", 10, "PL");
            given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("DE");

            var result = couponService.redeemCoupon("LATO", "1.2.3.4");

            assertThat(result).asInstanceOf(InstanceOfAssertFactories.type(RedeemResult.CountryNotAccepted.class))
                    .extracting(RedeemResult.CountryNotAccepted::couponCode)
                    .isEqualTo("LATO");
        }

        @Test
        void redeemCoupon_shouldReturnExpired_whenUsedMaxTimes() {
            couponService.createCoupon("LATO", 5, "PL");
            given(geoLocationClient.getCountryCode("1.2.3.4")).willReturn("PL");
            for (int i = 0; i < 5; i++) {
                couponService.redeemCoupon("LATO", "1.2.3.4");
            }

            var result = couponService.redeemCoupon("LATO", "1.2.3.4");

            assertThat(result).asInstanceOf(InstanceOfAssertFactories.type(RedeemResult.CouponExhausted.class))
                    .extracting(RedeemResult.CouponExhausted::couponCode)
                    .isEqualTo("LATO");
        }
    }
}