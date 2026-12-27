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
 * Guards the contrast pairs of A11Y-17 (WCAG 1.4.11 and 1.4.3) and A11Y-35 (WCAG 1.4.3) in the theme of the Torg Codex:
 * the boundary of form controls and of the progress bar, the text of field errors, the sort icons, and the links in
 * the system information bar. The parchment is {@code --codex-parchment} under the paper wash; a text field adds its
 * own light background on top.
 */
class CodexNonTextContrastTest {
    private static final double NON_TEXT = 3.0;
    private static final double TEXT = 4.5;
    private static final double[] PAPER_WASH = {250, 245, 232, 0.40};
    private static final double[] FIELD = {255, 253, 246, 0.65};
    private static final double[] WARNING = {255, 193, 7};

    @Test
    void controlBordersReachThreeToOne() throws IOException {
        String css = css("codex/codex.css");
        double[] border = rgba(css, "--codex-control-border");
        double[] parchment = blend(PAPER_WASH, hex(variable(css, "--codex-parchment")));
        double[] field = blend(FIELD, parchment);

        assertThat(contrast(blend(border, field), field)).isGreaterThanOrEqualTo(NON_TEXT);
        assertThat(contrast(blend(border, parchment), parchment)).isGreaterThanOrEqualTo(NON_TEXT);
        assertThat(rule(css, ".codex-reader-theme .form-control,\n.codex-reader-theme .form-select {"))
                .contains("border-color: var(--codex-control-border);");
        assertThat(rule(css, ".codex-reader-theme .form-check-input:not(:checked) {"))
                .contains("border-color: var(--codex-control-border);");
        assertThat(rule(css, ".codex-reader-theme .codex-progress {"))
                .contains("border: 1px solid var(--codex-control-border);");
        assertThat(css("admin/admin.css")).doesNotContain("border-color: var(--codex-rule);\n    color: var(--codex-ink)")
                .contains("border-color: var(--codex-control-border);");
    }

    @Test
    void fieldErrorsAndSortIconsReachTheirContrast() throws IOException {
        String css = css("codex/codex.css");
        double[] parchment = blend(PAPER_WASH, hex(variable(css, "--codex-parchment")));

        assertThat(contrast(hex(variable(css, "--codex-error")), parchment)).isGreaterThanOrEqualTo(TEXT);
        assertThat(contrast(hex(variable(css, "--codex-link")), parchment)).isGreaterThanOrEqualTo(NON_TEXT);
        assertThat(rule(css, ".codex-reader-theme {\n    --bs-form-invalid-color"))
                .contains("--bs-form-invalid-color: var(--codex-error);");
        assertThat(rule(css, ".codex-reader-theme .codex-sort-icon {")).contains("color: var(--bs-link-color);");
    }

    @Test
    void linksInTheSystemInformationBarAreDark() throws IOException {
        String block = rule(css("codex/codex.css"), ".codex-reader-theme .torg-system-information a,");

        assertThat(block).contains("color: #212529;", "text-decoration: underline;");
        assertThat(contrast(hex("#212529"), WARNING)).isGreaterThanOrEqualTo(TEXT);
    }

    private static String css(final String path) throws IOException {
        return new ClassPathResource("static/themes/" + path).getContentAsString(StandardCharsets.UTF_8);
    }

    private static String rule(final String css, final String selector) {
        int start = css.indexOf(selector);
        assertThat(start).as("rule %s", selector).isNotNegative();
        return css.substring(start, css.indexOf('}', start));
    }

    private static String variable(final String css, final String name) {
        Matcher matcher = Pattern.compile(Pattern.quote(name) + ":\\s*(#[0-9a-fA-F]{6});").matcher(css);
        assertThat(matcher.find()).as("variable %s", name).isTrue();
        return matcher.group(1);
    }

    private static double[] rgba(final String css, final String name) {
        Matcher matcher = Pattern.compile(Pattern.quote(name)
                + ":\\s*rgba\\((\\d+),\\s*(\\d+),\\s*(\\d+),\\s*([0-9.]+)\\);").matcher(css);
        assertThat(matcher.find()).as("variable %s", name).isTrue();
        return new double[]{Double.parseDouble(matcher.group(1)), Double.parseDouble(matcher.group(2)),
                Double.parseDouble(matcher.group(3)), Double.parseDouble(matcher.group(4))};
    }

    private static double[] hex(final String hex) {
        return new double[]{Integer.parseInt(hex.substring(1, 3), 16), Integer.parseInt(hex.substring(3, 5), 16),
                Integer.parseInt(hex.substring(5, 7), 16)};
    }

    private static double[] blend(final double[] foreground, final double[] background) {
        double alpha = foreground[3];
        return new double[]{foreground[0] * alpha + background[0] * (1 - alpha),
                foreground[1] * alpha + background[1] * (1 - alpha),
                foreground[2] * alpha + background[2] * (1 - alpha)};
    }

    private static double contrast(final double[] first, final double[] second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(final double[] rgb) {
        return 0.2126 * channel(rgb[0]) + 0.7152 * channel(rgb[1]) + 0.0722 * channel(rgb[2]);
    }

    private static double channel(final double value) {
        double scaled = value / 255.0;
        return scaled <= 0.03928 ? scaled / 12.92 : Math.pow((scaled + 0.055) / 1.055, 2.4);
    }
}
