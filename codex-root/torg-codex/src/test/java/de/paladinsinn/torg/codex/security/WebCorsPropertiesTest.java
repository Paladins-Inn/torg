/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The browser UI origin allowlist of {@link WebCorsProperties} drops blank entries, strips and de-duplicates
 * origins, and rejects wildcards and origins without an HTTP scheme (ADR-023).
 */
class WebCorsPropertiesTest {

    @Test
    void missingOrEmptyListMeansSameOriginOnly() {
        WebCorsProperties properties = new WebCorsProperties();
        properties.setAllowedOrigins(List.of("https://torg.example"));

        properties.setAllowedOrigins(null);
        assertThat(properties.getAllowedOrigins()).isEmpty();

        properties.setAllowedOrigins(List.of("https://torg.example"));
        properties.setAllowedOrigins(new ArrayList<>());
        assertThat(properties.getAllowedOrigins()).isEmpty();
    }

    @Test
    void cleansTheConfiguredOrigins() {
        WebCorsProperties properties = new WebCorsProperties();

        properties.setAllowedOrigins(Arrays.asList(
                null, " ", " https://torg.example ", "http://localhost:8080", "https://torg.example"));

        assertThat(properties.getAllowedOrigins())
                .containsExactly("https://torg.example", "http://localhost:8080");
        assertThatThrownBy(() -> properties.getAllowedOrigins().add("https://other.example"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsWildcardAndOriginsWithoutHttpScheme() {
        WebCorsProperties properties = new WebCorsProperties();

        assertThatThrownBy(() -> properties.setAllowedOrigins(List.of("*")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid browser UI CORS allowed origin: *");
        assertThatThrownBy(() -> properties.setAllowedOrigins(List.of("ftp://torg.example")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid browser UI CORS allowed origin: ftp://torg.example");
        assertThat(properties.getAllowedOrigins()).isEmpty();
    }
}
