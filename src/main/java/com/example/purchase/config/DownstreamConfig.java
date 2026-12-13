package com.example.purchase.config;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class DownstreamConfig {

    @Bean
    public RestClient downstreamRestClient(
            RestClient.Builder builder,
            DownstreamProperties properties
    ) {
        return builder
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory(properties.getTimeout()))
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get("correlationId");

                    if (correlationId != null) {
                        request.getHeaders().set(
                                "X-Correlation-Id",
                                correlationId
                        );
                    }

                    return execution.execute(request, body);
                })
                .build();
    }

    private SimpleClientHttpRequestFactory requestFactory(Duration timeout) {
        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);

        return factory;
    }
}