package com.dbiniek.empik.infrastructure.clients;


import com.dbiniek.empik.domain.coupon.GeoLocationClient;
import com.dbiniek.empik.infrastructure.clients.dto.IpApiResponse;
import com.dbiniek.empik.infrastructure.clients.dto.IpWhoResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Service
public class GeoLocationWithFallbackClient implements GeoLocationClient {

    private final RestClient restClient;
    private final GeoLocationMetrics geoLocationMetrics;

    private final String primaryUrl;
    private final String fallbackUrl;

    public GeoLocationWithFallbackClient(
            RestClient restClient,
            GeoLocationMetrics geoLocationMetrics,
            @Value("${geo.primary.url:https://ipwho.is}") String primaryUrl,
            @Value("${geo.fallback.url:http://ip-api.com}") String fallbackUrl) {
        this.restClient = restClient;
        this.geoLocationMetrics = geoLocationMetrics;
        this.primaryUrl = primaryUrl;
        this.fallbackUrl = fallbackUrl;
    }

    @Cacheable(value = "country_code", key = "#ip.trim()", unless = "#result == null")
    @Timed("geolocation.primary.time")
    @Counted("geolocation.primary.count")
    @CircuitBreaker(name = "geo-primary", fallbackMethod = "fallback")
    public String getCountryCode(String ip) {
        try {
            var response = restClient.get()
                    .uri(UriComponentsBuilder
                            .fromUriString(primaryUrl)
                            .pathSegment("{id}")
                            .buildAndExpand(ip)
                            .toUri())
                    .retrieve()
                    .body(IpWhoResponse.class);

            if (response == null || response.countryCode() == null) {
                throw new GeoLocationUnavailableException(ip);
            }
            geoLocationMetrics.primarySuccess();
            return response.countryCode();
        } catch (Exception e) {
            log.error("Primary geolocalisation response empty", e);
            geoLocationMetrics.primaryFailed();
            throw new GeoLocationUnavailableException(ip);
        }
    }

    @Cacheable(value = "country_code", key = "#ip.trim()", unless = "#result == null")
    @Timed("geolocation.fallback.time")
    @Counted("geolocation.fallback.count")
    @CircuitBreaker(name = "geo-fallback", fallbackMethod = "unavailable")
    String fallback(String ip, Throwable ex) {
        try {
            var response = restClient.get()
                    .uri(UriComponentsBuilder
                            .fromUriString(fallbackUrl)
                            .pathSegment("json", "{id}")
                            .buildAndExpand(ip)
                            .toUri())
                    .retrieve()
                    .body(IpApiResponse.class);

            if (response == null || response.countryCode() == null) {
                throw new GeoLocationUnavailableException(ip);
            }

            geoLocationMetrics.fallbackSuccess();
            return response.countryCode();
        } catch (Exception e) {
            log.error("Fallback geolocalisation failed", e);
            geoLocationMetrics.fallbackFailed();
            throw new GeoLocationUnavailableException(ip);
        }
    }

    private String unavailable(String ip, Throwable cause1, Throwable cause2) {
        throw new GeoLocationUnavailableException(ip);
    }
}
