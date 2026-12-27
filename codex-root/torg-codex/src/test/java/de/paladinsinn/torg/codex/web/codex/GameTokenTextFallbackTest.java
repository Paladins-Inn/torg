/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.domain.markup.GameTokenRegistry;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the text fallback of game tokens without an icon file (A11Y-24, WCAG 1.1.1): such a token, and an unknown
 * token, shows its name (the {@code aria-label} of the token) as visible text instead of an empty box.
 */
class GameTokenTextFallbackTest {

    @ParameterizedTest
    @ValueSource(strings = {"reload", "shotgun", "small", "dazing", "fatigues", "head", "dragon"})
    void aTokenWithoutAnIconShowsItsNameAsText(final String token) throws IOException {
        String css = new ClassPathResource("static/themes/codex/codex.css").getContentAsString(StandardCharsets.UTF_8);
        String cssClass = "." + GameTokenRegistry.cssClassFor(token);

        assertThat(css).as("no icon for %s", cssClass).doesNotContain(cssClass + " { background-image");
        int before = css.indexOf(cssClass + "::before");
        assertThat(before).as("text fallback of %s", cssClass).isNotNegative();
        String rule = css.substring(before, css.indexOf('}', before));
        assertThat(rule).contains("content: attr(aria-label);");
    }
}
