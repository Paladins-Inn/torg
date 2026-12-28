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
    @CsvSource({"2026-12-28, en, cb32e6fd2b225e6483e0e9738dd9354d6e4cfe0475cde82c54be729cf64ca8c7",
            "2026-12-28, de, 6a0a5a130a82481cb4abbdeed6fa4961e39a9c1fd0d9a17ec4652f4749deebf1",
            "2026-12-28, fr, c87aa710d442b7cb72140a1a600e3bce9bb027e125e4c7c7510969ae1f8f7763",
            "2026-12-28, es, 0ded83fa43ed79154f292cb3b578dcf0223e0ca7e5bf5d7055178cc2707a76c7"})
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
