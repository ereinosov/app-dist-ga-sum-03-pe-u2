package com.rtv.inspecciones.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(TurnosProperties.class)
public class RestClientConfig {
    @Bean
    public RestClient turnosRestClient(
            RestClient.Builder builder,
            TurnosProperties properties) {

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(
                properties.connectTimeoutMs());

        factory.setReadTimeout(
                properties.readTimeoutMs());

        return builder
                .baseUrl(properties.baseUrl())
                .requestFactory(factory)
                .build();
    }
}
