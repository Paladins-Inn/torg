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
 * of Torganized Play and the processing of the debriefs and reports by the AI service of Anthropic Ireland, Limited,
 * also in the USA and other countries. Its text never changes after the first release of the DCIS that holds it.
 */
class NewsConsentDeclarationVersion20261231Test {
    private final ClasspathNewsConsentDeclarations declarations = new ClasspathNewsConsentDeclarations();

    /** Never change a line: a new text gets a new version and new lines. */
    @ParameterizedTest
    @CsvSource({"en, 99b763a2ab7e97ab771651dd0f44c135d29e2cf0f6ec2fa490ef9d53730b1190",
            "de, 13d8158d6a513660df4253d5985b1cd989cbe3da50c08055c527698985bbc2b5",
            "fr, da857b295c1632d42605a53caed347fe64abfd52b214fc0d737c06f276b989e9",
            "es, d7fbe94ef438a25d59fba1ef3eea1c3db0df209cefbd9a0dc8f28284b1190b50"})
    void theVersionNeverChanges(final String language, final String sha256) throws Exception {
        try (InputStream file = getClass().getResourceAsStream("/dcis/news-consent/2026-12-31." + language + ".txt")) {
            assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file.readAllBytes())))
                    .isEqualTo(sha256);
        }
    }

    @Test
    void itIsThePresentVersionAndNamesTheAiProcessorAndThePlacesOfProcessing() {
        assertThat(declarations.presentVersion()).isEqualTo("2026-12-31");
        assertThat(declarations.find("2026-12-31", "en").orElseThrow().paragraphs().getFirst())
                .contains("other systems of Torganized Play", "Anthropic Ireland, Limited",
                        "also in the USA and other countries", "debriefs and reports")
                .doesNotContain("PBC");
        assertThat(declarations.find("2026-12-31", "de").orElseThrow().paragraphs().getFirst())
                .contains("anderen Systeme von Torganized Play", "Anthropic Ireland, Limited",
                        "auch in den USA und in anderen Ländern")
                .doesNotContain("PBC");
        assertThat(declarations.find("2026-12-31", "fr").orElseThrow().paragraphs().getFirst())
                .contains("autres systèmes de Torganized Play", "Anthropic Ireland, Limited",
                        "aussi aux États-Unis et dans d’autres pays")
                .doesNotContain("PBC");
        assertThat(declarations.find("2026-12-31", "es").orElseThrow().paragraphs().getFirst())
                .contains("demás sistemas de Torganized Play", "Anthropic Ireland, Limited",
                        "también en los Estados Unidos y en otros países")
                .doesNotContain("PBC");
    }
}
