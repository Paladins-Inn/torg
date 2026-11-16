/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Configuration properties governing restrictive cross-origin access for browser UI endpoints
 * ({@code torg.codex.web.cors.*}, FR-019, ADR-023).
 *
 * <p>Defaults to an empty origin allowlist so only same-origin browser requests are accepted unless
 * trusted origins are explicitly configured.</p>
 */
@ConfigurationProperties(prefix = "torg.codex.web.cors")
@Validated
@Getter
public class WebCorsProperties {

    private List<String> allowedOrigins = List.of();

    /**
     * Replaces the configured browser UI origin allowlist, stripping blank entries and rejecting wildcards.
     *
     * @param origins configured origin list
     */
    public void setAllowedOrigins(final List<String> origins) {
        if (origins == null || origins.isEmpty()) {
            this.allowedOrigins = List.of();
            return;
        }
        List<String> cleaned = origins.stream()
                .filter(origin -> origin != null && !origin.isBlank())
                .map(String::strip)
                .peek(origin -> {
                    if ("*".equals(origin)
                            || (!origin.startsWith("http://") && !origin.startsWith("https://"))) {
                        throw new IllegalArgumentException(
                                "Invalid browser UI CORS allowed origin: " + origin);
                    }
                })
                .distinct()
                .toList();
        this.allowedOrigins = List.copyOf(cleaned);
    }
}
