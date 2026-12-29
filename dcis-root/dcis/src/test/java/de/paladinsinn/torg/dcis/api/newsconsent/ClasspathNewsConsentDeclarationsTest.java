/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The declaration of the consent to the naming of an operative (ADR-041): a confirmed version never changes, every
 * language has it, and the privacy policy holds the same wording.
 */
class ClasspathNewsConsentDeclarationsTest {
    private final ClasspathNewsConsentDeclarations declarations = new ClasspathNewsConsentDeclarations();

    /** Never change a line: a new text gets a new version and new lines. */
    @ParameterizedTest
    @CsvSource({"2026-12-28, en, bc8eb7e84c9b5af6cc37833cb67025295834629e8e59958a00cecf9b0267583c",
            "2026-12-28, de, 21dd58cda28b04edbd6f13118f0fa953b0e96762ae3752be98737a2e07beb68e",
            "2026-12-28, fr, 1e1f6d07762eea71b4ec3a89d7b3e74d6c803c02fd009fc08ea261962de09fe7",
            "2026-12-28, es, ddf97714cdd1b560376ea56f1782e9577c2ed1550e03c578bbcdc12e2f77789b",
            "2026-12-29, de, a3938e283f0a6f66b00d3c042e5b8ba56be04d19973bdcff4c1b36cf13acbc4b",
            "2026-12-29, en, 06045d7e571ae709453d8df572c4d80f970b68a09fa251da2ea64fe4a56f6ea6",
            "2026-12-29, fr, 6f95229cac1a9ade505e95a7ca6b2d0df48685286a121cb050ec5e41f32f2092",
            "2026-12-29, es, f6f4d2de7576c534dc773d905db9f2512878dc8392d31552a065df534ae82cc7"})
    void aVersionNeverChanges(final String version, final String language, final String sha256) throws Exception {
        try (InputStream file = getClass().getResourceAsStream("/dcis/news-consent/" + version + "." + language
                + ".txt")) {
            assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file.readAllBytes())))
                    .isEqualTo(sha256);
        }
    }

    @Test
    void everyLanguageHasEveryVersion() {
        assertThat(declarations.presentVersion()).isEqualTo(ClasspathNewsConsentDeclarations.VERSIONS.getLast());
        for (String version : ClasspathNewsConsentDeclarations.VERSIONS) {
            for (String language : ClasspathNewsConsentDeclarations.LANGUAGES) {
                NewsConsentDeclaration text = declarations.find(version, language).orElseThrow();
                assertThat(text.paragraphs()).as(language).hasSize(4).allSatisfy(
                        paragraph -> assertThat(paragraph).doesNotContain("\n").doesNotContain("#").endsWith("."));
                assertThat(text.paragraphs().get(1)).as("the age").contains("16");
            }
        }
        assertThat(declarations.find("1999-01-01", "en")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"data-protection.md", "data-protection.de.md"})
    void thePrivacyPolicyHoldsTheSameWording(final String article) throws IOException {
        try (InputStream file = getClass().getResourceAsStream("/articles/" + article)) {
            String policy = new String(file.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^> ?", "")
                    .replaceAll("</?(p|blockquote)[^>]*>", "").replaceAll("\\s+", " ");
            assertThat(policy).contains("Version " + declarations.presentVersion() + ".");
            for (String language : ClasspathNewsConsentDeclarations.LANGUAGES) {
                assertThat(declarations.find(declarations.presentVersion(), language).orElseThrow().paragraphs())
                        .as(article + " " + language).allSatisfy(paragraph -> assertThat(policy).contains(paragraph));
            }
        }
    }

    @Test
    void theParagraphsAreSeparatedByEmptyLinesAndJoinedToOneLine() {
        String text = "# a comment\n\n First line \r\n  second\n \t\n\n\nNext\n# hidden\n one \n\n";

        assertThat(paragraphs(text)).containsExactly("First line second", "Next one");
        assertThat(paragraphs("")).containsExactly("");
        assertThat(paragraphs("a" + " ".repeat(200_000) + "b")).hasSize(1);
    }

    private static List<String> paragraphs(final String text) {
        return ClasspathNewsConsentDeclarations.paragraphs(new java.io.ByteArrayInputStream(
                text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void aMissingTextStopsTheStart() {
        List<String> versions = List.of("1999-01-01");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new ClasspathNewsConsentDeclarations(versions))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("1999-01-01.en.txt");
    }

    @Test
    void anUnreadableTextStopsTheStart() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("synthetic failure");
            }
        };
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ClasspathNewsConsentDeclarations.paragraphs(broken))
                .isInstanceOf(java.io.UncheckedIOException.class);
    }
}
