/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the design tokens of the base identity in {@code cen.css} (ADR-065, WCAG 2.1 AA 1.4.3 and 1.4.11): every
 * text pair keeps a contrast of at least 4.5:1, every control and the focus ring at least 3:1, and the banner and the
 * ticker badge use the navy and the red of the logo.
 */
class CenThemeContrastTest {
    private static String root() throws IOException {
        String css = new ClassPathResource("static/css/cen.css").getContentAsString(StandardCharsets.UTF_8);
        int start = css.indexOf(":root {");
        assertThat(start).isNotNegative();
        return css.substring(start, css.indexOf('}', start));
    }

    private static String token(final String root, final String name) {
        Matcher matcher = Pattern.compile(Pattern.quote(name) + ":\\s*(#[0-9a-fA-F]{6});").matcher(root);
        assertThat(matcher.find()).as("token %s", name).isTrue();
        return matcher.group(1);
    }

    @ParameterizedTest(name = "{0} on {1}")
    @CsvSource({
        "--cen-heading, --cen-background, 4.5",
        "--cen-text, --cen-background, 4.5",
        "--cen-text, --cen-surface, 4.5",
        "--cen-muted, --cen-background, 4.5",
        "--cen-muted, --cen-surface, 4.5",
        "--cen-link, --cen-background, 4.5",
        "--cen-link, --cen-surface, 4.5",
        "--cen-link-hover, --cen-background, 4.5",
        "--cen-accent-text, --cen-accent, 4.5",
        "--cen-accent-text, --cen-nav-background, 4.5",
        "--cen-breaking-text, --cen-breaking, 4.5",
        "--cen-info-text, --cen-info-background, 4.5",
        "--cen-alert-text, --cen-alert-background, 4.5",
        "--cen-system-text, --cen-system-background, 4.5",
        "--cen-rule, --cen-background, 3.0",
        "--cen-focus, --cen-background, 3.0",
        "--cen-focus, --cen-surface, 3.0",
        "--cen-focus-on-accent, --cen-accent, 3.0",
        "--cen-focus-on-accent, --cen-nav-background, 3.0"
    })
    void theTokenPairHasEnoughContrast(final String foreground, final String background, final double minimum)
            throws IOException {
        String root = root();

        assertThat(contrast(token(root, foreground), token(root, background))).isGreaterThanOrEqualTo(minimum);
    }

    @Test
    void theTokensUseTheColoursOfTheLogo() throws IOException {
        String root = root().toLowerCase();

        assertThat(root).contains("--cen-accent: #0b2b70;", "--cen-breaking: #c8102e;");
    }

    private static double contrast(final String foreground, final String background) {
        double first = luminance(foreground);
        double second = luminance(background);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    private static double luminance(final String hex) {
        return 0.2126 * channel(hex, 1) + 0.7152 * channel(hex, 3) + 0.0722 * channel(hex, 5);
    }

    private static double channel(final String hex, final int offset) {
        double value = Integer.parseInt(hex.substring(offset, offset + 2), 16) / 255.0;
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
