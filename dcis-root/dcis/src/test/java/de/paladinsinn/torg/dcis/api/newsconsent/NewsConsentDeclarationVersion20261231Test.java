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
    @CsvSource({"en, 289f3cebc12896fd70671a2a179c6f284703c9e016e47104d34e087e1c00d443",
            "de, fa575832c4aa230c6f7b15a00df5a1f0bc43ce2f94ec443d2be7878cd99972eb",
            "fr, f78f680c1cf909c31f2a6c5305c55a8d21339ddb9d6da555f0c7e520e61238c7",
            "es, d091b1e001c31b99f6b241cd0f619f15745eac02ce9769c396de3023075cf4ca"})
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

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en|external service provider|placeholders|train its models|subprocessors|standard contractual clauses"
                    + "|decision points|My copyright remains with me",
            "de|externer Dienstleister|Platzhalter|trainieren|Unterauftragsverarbeiter|Standardvertragsklauseln"
                    + "|Wendepunkten|Mein Urheberrecht bleibt bei mir",
            "fr|prestataire externe|marqueurs|entraîner ses modèles|sous-traitants ultérieurs|clauses contractuelles types"
                    + "|points de décision|mon droit d’auteur",
            "es|proveedor externo|marcadores|entrenar sus modelos|subencargados|cláusulas contractuales tipo"
                    + "|puntos de decisión|Mis derechos de autor"})
    void itExplainsTheProviderTheMinimisationTheTransfersAndTheRights(final String language, final String provider,
            final String placeholders, final String training, final String subprocessors, final String clauses,
            final String scope, final String copyright) {
        var paragraphs = declarations.find("2026-12-31", language).orElseThrow().paragraphs();

        assertThat(paragraphs.getFirst()).contains(provider, placeholders, training, subprocessors, clauses, scope);
        assertThat(paragraphs.get(1)).contains(copyright);
    }
}
