package com.dbiniek.empik.infrastructure.rest.coupon;

import com.dbiniek.empik.application.coupon.dto.CouponDto;
import com.dbiniek.empik.application.coupon.dto.RedeemDto;
import com.dbiniek.empik.infrastructure.TestConfig;
import com.dbiniek.empik.infrastructure.persistence.coupon.JpaCouponRepository;
import com.dbiniek.empik.infrastructure.rest.coupon.dto.CreateCouponDto;
import com.dbiniek.empik.infrastructure.rest.coupon.dto.RedeemCouponDto;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import(TestConfig.class)
@WireMockTest(httpPort = 8089)
class CouponControllerE2E {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JpaCouponRepository couponRepository;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("geo.primary.url", () -> "http://localhost:8089");
        registry.add("geo.fallback.url", () -> "http://localhost:8089");
    }

    @BeforeEach
    void cleanup() {
        couponRepository.deleteAll();
    }

    @Nested
    @DisplayName("POST /v1/coupon")
    class CreateCoupon {

        @Test
        @DisplayName("should return 201 when coupon is created")
        void shouldReturn201_whenCreated() {
            var response = restTemplate.postForEntity(url("/v1/coupon"), new CreateCouponDto("LATO", 10, "PL"), CouponDto.class);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getBody()).isNotNull();
        }

        @Test
        @DisplayName("should return 409 when coupon already exists")
        void shouldReturn409_whenAlreadyExists() {
            var request = new CreateCouponDto("LATO", 10, "PL");
            restTemplate.postForEntity(url("/v1/coupon"), request, CouponDto.class);

            var response = restTemplate.postForEntity(url("/v1/coupon"), request, CouponDto.class);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        }
    }

    @Nested
    @DisplayName("PUT /v1/coupon/redeem")
    class RedeemCoupon {

        @BeforeEach
        void createCoupon() {
            restTemplate.postForEntity(url("/v1/coupon"), new CreateCouponDto("LATO", 3, "PL"), CouponDto.class);
        }

        @Test
        @DisplayName("should return 200 when coupon is redeemed successfully")
        void shouldReturn202_whenRedeemed() {
            stubGeolocalisation("PL");

            var response = redeem("LATO");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("should return 200 when coupon is redeemed successfully - no country")
        void shouldReturn202_whenRedeemed_no_country() {
            restTemplate.postForEntity(url("/v1/coupon"), new CreateCouponDto("WIOSNA", 3, null), CouponDto.class);

            var response = redeem("WIOSNA");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("should return 404 when coupon does not exist")
        void shouldReturn404_whenCouponNotFound() {
            var response = redeem("NOT_EXIST");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("should return 403 when country is not allowed")
        void shouldReturn403_whenCountryNotAllowed() {
            stubGeolocalisation("DE");

            var response = redeem("LATO");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("should return 410 when coupon is exhausted")
        void shouldReturn410_whenCouponExpired() {
            stubGeolocalisation("PL");
            for (int i = 0; i < 3; i++) {
                redeem("LATO");
            }
            var response = redeem("LATO");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GONE);
        }

        private ResponseEntity<RedeemDto> redeem(String code) {
            return restTemplate.exchange(url("/v1/coupon/redeem"), HttpMethod.PUT, new HttpEntity<>(new RedeemCouponDto(code)), RedeemDto.class);
        }
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private static void stubGeolocalisation(String code) {
        stubFor(get(urlPathEqualTo("/127.0.0.1")).willReturn(okJson("{\"country_code\": \"" + code + "\" }")));
    }
}