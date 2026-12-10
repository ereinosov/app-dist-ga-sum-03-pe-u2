package com.rtv.inspecciones.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "turnos")
public record TurnosProperties(
        String baseUrl,
        int connectTimeoutMs,
        int readTimeoutMs) {
}
