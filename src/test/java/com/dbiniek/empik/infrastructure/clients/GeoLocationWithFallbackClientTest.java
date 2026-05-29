package com.dbiniek.empik.infrastructure.clients;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@WireMockTest
@ExtendWith(MockitoExtension.class)
class GeoLocationWithFallbackClientTest {

    @Mock
    private GeoLocationMetrics geoLocationMetrics;

    private GeoLocationWithFallbackClient client;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wm) {
        RestClient restClient = RestClient.builder().build();
        client = new GeoLocationWithFallbackClient(restClient, geoLocationMetrics, wm.getHttpBaseUrl(), wm.getHttpBaseUrl());
    }

    @Test
    void shouldReturnCountryCode_whenPrimaryResponds() {
        stubFor(get(urlPathEqualTo("/142.250.120.100")).willReturn(okJson("""
                {
                    "ip": "142.250.120.100",
                    "success": true,
                    "type": "IPv4",
                    "continent": "North America",
                    "continent_code": "NA",
                    "country": "United States",
                    "country_code": "US",
                    "region": "District of Columbia",
                    "region_code": "DC",
                    "city": "Washington",
                    "latitude": 38.9071923,
                    "longitude": -77.0368707,
                    "is_eu": false,
                    "postal": "20500",
                    "calling_code": "1",
                    "capital": "Washington D.C.",
                    "borders": "CA,MX",
                    "flag": {
                        "img": "https://cdn.ipwhois.io/flags/us.svg",
                        "emoji": "🇺🇸",
                        "emoji_unicode": "U+1F1FA U+1F1F8"
                    },
                    "connection": {
                        "asn": 15169,
                        "org": "Google LLC",
                        "isp": "Google LLC",
                        "domain": ""
                    },
                    "timezone": {
                        "id": "America/New_York",
                        "abbr": "EDT",
                        "is_dst": true,
                        "offset": -14400,
                        "utc": "-04:00"
                    },
                    "readme": "https://ipwhois.io/docs"
                }
                """)));

        var result = client.getCountryCode("142.250.120.100");
        assertThat(result).isEqualTo("US");
    }

    @Test
    void shouldCallFallback_whenPrimary_Returns500() {
        stubFor(get(urlPathEqualTo("/json/142.250.120.100"))
                .willReturn(okJson("""
                            {
                                                         "status": "success",
                                                         "country": "United States",
                                                         "countryCode": "US",
                                                         "region": "CA",
                                                         "regionName": "California",
                                                         "city": "Mountain View",
                                                         "zip": "94043",
                                                         "lat": 37.4225,
                                                         "lon": -122.085,
                                                         "timezone": "America/Los_Angeles",
                                                         "isp": "Google LLC",
                                                         "org": "Google LLC",
                                                         "as": "AS15169 Google LLC",
                                                         "query": "142.250.120.100"
                                                     }
                        """)));

        var result = client.fallback("142.250.120.100", new RuntimeException("primary down"));

        assertThat(result).isEqualTo("US");
    }

    @Test
    void shouldThrow_whenPrimaryReturns_EmptyBody() {
        stubFor(get(urlPathEqualTo("/1.2.3.4")).willReturn(okJson("{}")));
        assertThatThrownBy(() -> client.getCountryCode("1.2.3.4")).isInstanceOf(GeoLocationUnavailableException.class);
    }
}