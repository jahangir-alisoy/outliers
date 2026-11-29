package com.outliers.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String url, String apiUrl, String corsOrigins, String jwtSecret, long jwtTtlHours,
                            String reminderZone, String encryptionKey) {
    private static final Pattern TRAILING_SLASHES = Pattern.compile("/+$");

    public AppProperties {
        url = withoutTrailingSlash(url);
        apiUrl = withoutTrailingSlash(apiUrl);
    }

    public ZoneId zone() {
        return ZoneId.of(reminderZone);
    }

    public List<String> allowedOrigins() {
        return Arrays.stream(corsOrigins.split(","))
                .map(AppProperties::withoutTrailingSlash)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }

    private static String withoutTrailingSlash(String value) {
        return value == null ? "" : TRAILING_SLASHES.matcher(value.strip()).replaceAll("");
    }
}
