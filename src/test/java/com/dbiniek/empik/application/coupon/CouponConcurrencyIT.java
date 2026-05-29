package com.dbiniek.empik.application.coupon;

import com.dbiniek.empik.application.coupon.dto.CreateResult;
import com.dbiniek.empik.domain.coupon.GeoLocationClient;
import com.dbiniek.empik.infrastructure.persistence.coupon.JpaCouponRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@SpringBootTest
@Testcontainers
public class CouponConcurrencyIT {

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

    @Test
    void createCoupon_shouldCreateOnlyOne_underConcurrentLoad() {
        int threads = 1000;
        var results = new ConcurrentHashMap<Class<? extends CreateResult>, Integer>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    var result = couponService.createCoupon("CONCURRENT", 10, "PL");
                    results.compute(result.getClass(), (k, v) -> v == null ? 1 : v + 1);
                });
            }
        }

        assertThat(results.get(CreateResult.Created.class)).isEqualTo(1);
        assertThat(results.get(CreateResult.AlreadyExist.class)).isEqualTo(threads - 1);
    }

    @Test
    void redeem_shouldNotExceedMaxUse_underConcurrentLoad() {
        var maxUse = 100;
        couponService.createCoupon("CONCURRENT", maxUse, null);
        given(geoLocationClient.getCountryCode(any())).willReturn("PL");

        int threads = 1000;
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    couponService.redeemCoupon("CONCURRENT", "1.2.3.4");
                });
            }
        }

        var coupon = couponRepository.findByCode("CONCURRENT").orElseThrow();
        assertThat(coupon.currentUse()).isEqualTo(maxUse);
    }
}
