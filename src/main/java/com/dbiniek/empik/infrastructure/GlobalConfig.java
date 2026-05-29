package com.dbiniek.empik.infrastructure;

import io.micrometer.core.aop.TimedAspect;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class GlobalConfig {

    @Bean
    public RestClient restClient() {
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(500))
                .build();

        var clientHttpRequestFactory = new JdkClientHttpRequestFactory(httpClient);
        clientHttpRequestFactory.setReadTimeout(Duration.ofMillis(500));

        return RestClient.builder()
                .requestFactory(clientHttpRequestFactory)
                .build();
    }

    @Bean
    public TimedAspect timedAspect(MeterRegistry registry) {
        return new TimedAspect(registry);
    }

    @Bean
    public CacheManager cacheManager() {
        return new CaffeineCacheManager();
    }
}
