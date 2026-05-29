package com.dbiniek.empik.infrastructure.clients;

import com.dbiniek.empik.domain.coupon.CouponRepository;
import com.dbiniek.empik.infrastructure.TestConfig;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@EnableAutoConfiguration(exclude = {
        DataSourceAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class,
        FlywayAutoConfiguration.class
})
@Import(TestConfig.class)
@WireMockTest(httpPort = 8089)
class GeoLocationWithFallbackClientIT {

    @Autowired
    private GeoLocationWithFallbackClient client;
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;
    @Autowired
    private CacheManager cacheManager;
    @MockitoBean
    private CouponRepository couponRepository;

    @BeforeEach
    void resetCircuitBreaker() {
        circuitBreakerRegistry.circuitBreaker("geo-primary").reset();
        circuitBreakerRegistry.circuitBreaker("geo-fallback").reset();
        cacheManager.getCache("country_code").clear();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("geo.primary.url", () -> "http://localhost:8089");
        registry.add("geo.fallback.url", () -> "http://localhost:8089");
    }

    @Test
    void shouldCallFallback_whenPrimaryFails() {
        stubFor(get(urlPathEqualTo("/1.2.3.4")).willReturn(serverError()));

        stubFor(get(urlPathEqualTo("/json/1.2.3.4"))
                .willReturn(okJson("""
                            { "countryCode": "PL" }
                        """)));

        var result = client.getCountryCode("1.2.3.4");

        assertThat(result).isEqualTo("PL");
    }

    @Test
    void shouldThrow_whenBothProvidersFail() {
        stubFor(get(anyUrl()).willReturn(serverError()));

        assertThatThrownBy(() -> client.getCountryCode("1.2.3.4")).isInstanceOf(GeoLocationUnavailableException.class);
    }

    @Test
    void shouldOpenCircuitBreaker_afterThresholdReached() {
        stubFor(get(urlPathMatching("/.*")).willReturn(serverError()));

        int calls = 7;
        for (int i = 0; i < calls; i++) {
            try {
                client.getCountryCode("1.2.3.4");
            } catch (Exception ignored) {
            }
        }

        var primary = circuitBreakerRegistry.circuitBreaker("geo-primary");
        assertThat(primary.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(primary.getMetrics().getNumberOfFailedCalls()).isEqualTo(5);

        var fallback = circuitBreakerRegistry.circuitBreaker("geo-fallback");
        assertThat(fallback.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(fallback.getMetrics().getNumberOfFailedCalls()).isEqualTo(7);
    }

    @Test
    void shouldReturnCachedResult_onSecondCall() {
        stubFor(get(urlPathEqualTo("/1.2.3.4"))
                .willReturn(okJson("""
                            { "country_code": "PL" }
                        """)));

        client.getCountryCode("1.2.3.4");
        client.getCountryCode("1.2.3.4");
        client.getCountryCode("1.2.3.4");

        verify(1, getRequestedFor(urlPathEqualTo("/1.2.3.4")));
    }

    @Test
    void shouldNotCacheFailedLookup() {
        stubFor(get(anyUrl()).willReturn(serverError()));

        try {
            client.getCountryCode("1.2.3.4");
        } catch (Exception ignored) {
        }
        try {
            client.getCountryCode("1.2.3.4");
        } catch (Exception ignored) {
        }

        verify(2, getRequestedFor(urlPathEqualTo("/1.2.3.4")));
    }
}