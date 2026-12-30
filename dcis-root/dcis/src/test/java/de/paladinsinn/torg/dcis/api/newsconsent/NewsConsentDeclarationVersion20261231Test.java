/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The version {@code 2026-12-31} of the declaration (ADR-041): it adds the copies of the articles to the other systems
 * of Torganized Play and the processing of the debriefs and reports by the AI service of Anthropic in the USA. Its text
 * never changes.
 */
class NewsConsentDeclarationVersion20261231Test {
    private final ClasspathNewsConsentDeclarations declarations = new ClasspathNewsConsentDeclarations();

    /** Never change a line: a new text gets a new version and new lines. */
    @ParameterizedTest
    @CsvSource({"en, c27216ae2f9ffa51f7de4aa53c5b314795cda0d1f1a383b1665599867cb1faab",
            "de, 4552049eecce05f56dbe053de23c27a5e6d819e851d1ad164852d07e6064eb29",
            "fr, 8c3935c2342cf6d1266ace9884e0712187af6ca33bdbb2a619d87a6592e2010d",
            "es, db567cbf6a0a96ecc45ef2b5d4411cd9fc12439b243721260b93e2b46fca464e"})
    void theVersionNeverChanges(final String language, final String sha256) throws Exception {
        try (InputStream file = getClass().getResourceAsStream("/dcis/news-consent/2026-12-31." + language + ".txt")) {
            assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file.readAllBytes())))
                    .isEqualTo(sha256);
        }
    }

    @Test
    void itIsThePresentVersionAndNamesTheAiProcessingInTheUsa() {
        assertThat(declarations.presentVersion()).isEqualTo("2026-12-31");
        assertThat(declarations.find("2026-12-31", "en").orElseThrow().paragraphs().getFirst())
                .contains("other systems of Torganized Play", "Anthropic PBC in the USA", "debriefs and reports");
        assertThat(declarations.find("2026-12-31", "de").orElseThrow().paragraphs().getFirst())
                .contains("anderen Systeme von Torganized Play", "Anthropic PBC in den USA");
        assertThat(declarations.find("2026-12-31", "fr").orElseThrow().paragraphs().getFirst())
                .contains("autres systèmes de Torganized Play", "Anthropic PBC aux États-Unis");
        assertThat(declarations.find("2026-12-31", "es").orElseThrow().paragraphs().getFirst())
                .contains("demás sistemas de Torganized Play", "Anthropic PBC en los Estados Unidos");
    }
}
