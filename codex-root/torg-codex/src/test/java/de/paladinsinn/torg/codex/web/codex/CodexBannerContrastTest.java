/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the colours of the dark banner {@code .codex-banner} of the reader theme (A11Y-23, WCAG 1.4.3): the banner sits
 * inside a parchment card, whose dark heading colour would otherwise win over the light colour of the banner, so the
 * heading of the sign-in page was almost invisible (1.16:1).
 */
class CodexBannerContrastTest {
    private static final String BANNER = ".codex-reader-theme .codex-banner {";
    private static final double AA_NORMAL_TEXT = 4.5;

    @Test
    void theBannerReassertsTheLightPaletteForHeadingsAndText() throws IOException {
        String block = ruleBlock(css(), BANNER);

        assertThat(block).contains(
                "color: var(--codex-on-dark);",
                "--bs-heading-color: var(--codex-on-dark);",
                "--bs-body-color: var(--codex-on-dark);",
                "--bs-emphasis-color: #ffffff;",
                "--bs-link-color: var(--codex-accent-bright);");
    }

    @Test
    void headingsInsideTheBannerUseTheLightColour() throws IOException {
        String block = ruleBlock(css(),
                ".codex-reader-theme .codex-banner :is(h1, h2, h3, h4, h5, h6, .h1, .h2, .h3, .h4, .h5, .h6) {");

        assertThat(block).contains("color: var(--codex-on-dark);");
    }

    @Test
    void theLightColourOfTheBannerHasEnoughContrastToItsBackground() throws IOException {
        String css = css();

        double ratio = contrast(variable(css, "--codex-on-dark"), variable(css, "--codex-brand-bg"));

        assertThat(ratio).isGreaterThanOrEqualTo(AA_NORMAL_TEXT);
    }

    private static String css() throws IOException {
        return new ClassPathResource("static/themes/codex/codex.css").getContentAsString(StandardCharsets.UTF_8);
    }

    private static String ruleBlock(final String css, final String selector) {
        int start = css.indexOf(selector);
        assertThat(start).as("rule %s", selector).isNotNegative();
        return css.substring(start, css.indexOf('}', start));
    }

    private static String variable(final String css, final String name) {
        Matcher matcher = Pattern.compile(Pattern.quote(name) + ":\\s*(#[0-9a-fA-F]{6});").matcher(css);
        assertThat(matcher.find()).as("variable %s", name).isTrue();
        return matcher.group(1);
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
