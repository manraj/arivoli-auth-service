package com.arivoliacademy.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

    private List<String> allowedOrigins = new ArrayList<>();

    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(List<String> allowedOrigins) {
        if (allowedOrigins == null) {
            this.allowedOrigins = new ArrayList<>();
            return;
        }
        this.allowedOrigins = allowedOrigins.stream()
                .flatMap(origin -> splitOrigins(origin).stream())
                .map(CorsProperties::normalizeOrigin)
                .filter(origin -> !origin.isBlank())
                .distinct()
                .toList();
    }

    private static List<String> splitOrigins(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        if (!value.contains(",")) {
            return List.of(value);
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(part -> !part.isBlank())
                .toList();
    }

    /** Browsers send Origin without a trailing slash; normalize env/config values to match. */
    private static String normalizeOrigin(String origin) {
        String trimmed = origin.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
